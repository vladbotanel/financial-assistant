package com.financialassistant.recurring;

import com.financialassistant.account.Account;
import com.financialassistant.account.AccountService;
import com.financialassistant.category.Category;
import com.financialassistant.category.CategoryService;
import com.financialassistant.common.BusinessException;
import com.financialassistant.common.Money;
import com.financialassistant.common.NotFoundException;
import com.financialassistant.notification.NotificationService;
import com.financialassistant.notification.NotificationType;
import com.financialassistant.recurring.RecurringDtos.ProcessResult;
import com.financialassistant.recurring.RecurringDtos.RecurringPaymentRequest;
import com.financialassistant.recurring.RecurringDtos.RecurringPaymentResponse;
import com.financialassistant.transaction.TransactionDtos.TransactionResponse;
import com.financialassistant.transaction.TransactionRepository;
import com.financialassistant.transaction.TransactionService;
import com.financialassistant.transaction.TransactionType;
import com.financialassistant.user.User;
import com.financialassistant.user.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecurringPaymentService {
    /** Cu cate zile inainte de scadenta se trimite reminder. */
    static final int REMINDER_DAYS = 2;
    /** Protectie: cate perioade restante se pot inregistra o data pentru aceeasi plata. */
    private static final int MAX_CATCH_UP = 12;

    private final RecurringPaymentRepository payments;
    private final TransactionRepository transactions;
    private final TransactionService transactionService;
    private final AccountService accountService;
    private final CategoryService categoryService;
    private final UserService userService;
    private final NotificationService notifications;

    @Transactional(readOnly = true)
    public List<RecurringPaymentResponse> list(Long userId) {
        userService.getEntity(userId);
        return payments.findByUserIdOrderByNextDueDate(userId).stream().map(RecurringPaymentResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public RecurringPaymentResponse get(Long id) {
        return RecurringPaymentResponse.from(getEntity(id));
    }

    @Transactional(readOnly = true)
    public List<RecurringPaymentResponse> upcoming(Long userId, int days) {
        userService.getEntity(userId);
        LocalDate today = LocalDate.now();
        return payments.findUpcoming(userId, today, today.plusDays(days)).stream()
                .map(RecurringPaymentResponse::from).toList();
    }

    @Transactional
    public RecurringPaymentResponse create(RecurringPaymentRequest request) {
        RecurringPayment r = new RecurringPayment();
        apply(r, request);
        return RecurringPaymentResponse.from(payments.save(r));
    }

    @Transactional
    public RecurringPaymentResponse update(Long id, RecurringPaymentRequest request) {
        RecurringPayment r = getEntity(id);
        apply(r, request);
        return RecurringPaymentResponse.from(r);
    }

    /** Tranzactiile deja generate raman (sunt istoric), doar se dezleaga de plata recurenta. */
    @Transactional
    public void delete(Long id) {
        RecurringPayment r = getEntity(id);
        transactions.detachRecurringPayment(id);
        payments.delete(r);
    }

    /**
     * Operatie complexa: inregistreaza automat toate platile scadente pana la data data:
     * creeaza tranzactiile, avanseaza scadenta, trimite notificari. Daca nu sunt bani in cont,
     * plata ramane scadenta si utilizatorul primeste notificare PAYMENT_FAILED.
     */
    @Transactional
    public ProcessResult processDue(LocalDate until) {
        int processed = 0, failed = 0;
        List<TransactionResponse> created = new ArrayList<>();
        for (RecurringPayment r : payments.findDueUntil(until)) {
            int iterations = 0;
            while (r.getNextDueDate() != null && !r.getNextDueDate().isAfter(until) && iterations++ < MAX_CATCH_UP) {
                // verificam fondurile inainte, ca o plata esuata sa nu anuleze tranzactia DB a celorlalte
                if (!accountService.canApply(r.getAccount(), r.getAmount().negate())) {
                    failed++;
                    notifications.notify(r.getUser(), NotificationType.PAYMENT_FAILED, "Plata esuata: " + r.getName(),
                            "Nu sunt suficienti bani in contul '" + r.getAccount().getName() + "' pentru plata de "
                                    + r.getAmount() + " " + r.getAccount().getCurrency() + ". Vom reincerca.");
                    break;
                }
                LocalDate due = r.getNextDueDate();
                created.add(transactionService.createFromRecurring(r, due));
                r.setNextDueDate(r.getFrequency().next(due));
                processed++;
                notifications.notify(r.getUser(), NotificationType.PAYMENT_PROCESSED, "Plata inregistrata: " + r.getName(),
                        r.getAmount() + " " + r.getAccount().getCurrency() + " din '" + r.getAccount().getName()
                                + "'. Urmatoarea scadenta: " + r.getNextDueDate() + ".");
            }
        }
        log.info("Plati recurente procesate pana la {}: {} reusite, {} esuate", until, processed, failed);
        return new ProcessResult(until, processed, failed, 0, created);
    }

    /** Trimite reminder pentru platile care vor fi scadente in urmatoarele zile (o singura data pe scadenta). */
    @Transactional
    public int sendReminders(LocalDate today) {
        int sent = 0;
        for (RecurringPayment r : payments.findDueUntil(today.plusDays(REMINDER_DAYS))) {
            if (r.getNextDueDate().isBefore(today)) continue; // restantele se trateaza la processDue
            LocalDate windowStart = r.getNextDueDate().minusDays(REMINDER_DAYS);
            if (r.getLastReminderDate() != null && !r.getLastReminderDate().isBefore(windowStart)) continue;
            notifications.notify(r.getUser(), NotificationType.PAYMENT_DUE, "Plata scadenta: " + r.getName(),
                    r.getAmount() + " " + r.getAccount().getCurrency() + " vor fi platiti pe " + r.getNextDueDate()
                            + " din '" + r.getAccount().getName() + "' (sold actual: " + r.getAccount().getBalance() + ").");
            r.setLastReminderDate(today);
            sent++;
        }
        return sent;
    }

    @Transactional
    public ProcessResult runDaily(LocalDate today) {
        int reminders = sendReminders(today);
        ProcessResult result = processDue(today);
        return new ProcessResult(result.processedUntil(), result.processed(), result.failed(), reminders,
                result.createdTransactions());
    }

    private void apply(RecurringPayment r, RecurringPaymentRequest request) {
        User user = userService.getEntity(request.userId());
        Account account = accountService.getEntity(request.accountId());
        Category category = categoryService.getEntity(request.categoryId());
        if (!account.getUser().getId().equals(user.getId()) || !category.getUser().getId().equals(user.getId())) {
            throw new BusinessException("Contul si categoria trebuie sa apartina utilizatorului");
        }
        if (category.getType() != TransactionType.EXPENSE) {
            throw new BusinessException("Platile recurente trebuie sa aiba o categorie de cheltuieli");
        }
        r.setUser(user);
        r.setAccount(account);
        r.setCategory(category);
        r.setName(request.name().trim());
        r.setAmount(Money.of(request.amount()));
        r.setFrequency(request.frequency());
        if (!request.nextDueDate().equals(r.getNextDueDate())) r.setLastReminderDate(null);
        r.setNextDueDate(request.nextDueDate());
        r.setActive(request.active() == null || request.active());
    }

    private RecurringPayment getEntity(Long id) {
        return payments.findById(id).orElseThrow(() -> new NotFoundException("Plata recurenta", id));
    }
}
