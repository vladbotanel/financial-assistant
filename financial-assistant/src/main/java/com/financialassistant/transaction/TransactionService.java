package com.financialassistant.transaction;

import com.financialassistant.account.Account;
import com.financialassistant.account.AccountService;
import com.financialassistant.ai.CategorizationService;
import com.financialassistant.ai.CategorizationService.CategorySuggestion;
import com.financialassistant.budget.BudgetAlertService;
import com.financialassistant.category.Category;
import com.financialassistant.category.CategoryService;
import com.financialassistant.common.BusinessException;
import com.financialassistant.common.Money;
import com.financialassistant.common.NotFoundException;
import com.financialassistant.notification.LiveUpdatePublisher;
import com.financialassistant.recurring.RecurringPayment;
import com.financialassistant.transaction.TransactionDtos.TransactionFilter;
import com.financialassistant.transaction.TransactionDtos.TransactionRequest;
import com.financialassistant.transaction.TransactionDtos.TransactionResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class TransactionService {
    private final TransactionRepository transactions;
    private final AccountService accountService;
    private final CategoryService categoryService;
    private final BudgetAlertService budgetAlerts;
    private final CategorizationService categorizer;
    private final LiveUpdatePublisher live;

    public Transaction getEntity(Long id) {
        return transactions.findById(id).orElseThrow(() -> new NotFoundException("Tranzactia", id));
    }

    @Transactional(readOnly = true)
    public TransactionResponse get(Long id) {
        return TransactionResponse.from(getEntity(id));
    }

    /** Cautare filtrata (cont, categorie, tip, interval de date, interval de suma, text). */
    @Transactional(readOnly = true)
    public List<TransactionResponse> search(TransactionFilter filter) {
        if (filter.userId() == null) throw new BusinessException("userId este obligatoriu");
        Sort sort = Sort.by(Sort.Order.desc("date"), Sort.Order.desc("id"));
        return transactions.findAll(TransactionSpecifications.matching(filter), sort).stream()
                .map(TransactionResponse::from).toList();
    }

    /**
     * Creeaza o tranzactie: actualizeaza soldul contului, alege categoria cu AI daca e cerut,
     * verifica bugetul (si trimite alerta live daca e depasit) si anunta clientii prin WebSocket.
     */
    @Transactional
    public TransactionResponse create(TransactionRequest request) {
        Account account = accountService.getEntity(request.accountId());
        Transaction t = new Transaction();
        t.setAccount(account);
        t.setType(request.type());
        t.setAmount(Money.of(request.amount()));
        t.setDescription(trimToNull(request.description()));
        t.setDate(request.date() == null ? LocalDate.now() : request.date());
        resolveCategory(t, request);

        accountService.applyDelta(account, t.signedAmount());
        t = transactions.save(t);

        if (t.getType() == TransactionType.EXPENSE && t.getCategory() != null) {
            budgetAlerts.checkAfterExpense(t.getCategory(), t.getDate(), t.getAmount());
        }
        TransactionResponse dto = TransactionResponse.from(t);
        live.sendUpdate(account.getUser().getId(), "TRANSACTION_CREATED", dto);
        return dto;
    }

    /** Folosit de procesarea automata a platilor recurente. */
    @Transactional
    public TransactionResponse createFromRecurring(RecurringPayment payment, LocalDate dueDate) {
        Transaction t = new Transaction();
        t.setAccount(payment.getAccount());
        t.setType(TransactionType.EXPENSE);
        t.setAmount(payment.getAmount());
        t.setCategory(payment.getCategory());
        t.setDescription(payment.getName() + " (plata recurenta)");
        t.setDate(dueDate);
        t.setRecurringPayment(payment);
        accountService.applyDelta(payment.getAccount(), t.signedAmount());
        t = transactions.save(t);
        budgetAlerts.checkAfterExpense(t.getCategory(), t.getDate(), t.getAmount());
        TransactionResponse dto = TransactionResponse.from(t);
        live.sendUpdate(payment.getUser().getId(), "TRANSACTION_CREATED", dto);
        return dto;
    }

    /** Editare: se anuleaza efectul vechi asupra soldului si se aplica cel nou (si pe alt cont, daca s-a schimbat). */
    @Transactional
    public TransactionResponse update(Long id, TransactionRequest request) {
        Transaction t = getEntity(id);
        if (t.getAccount().isDeleted()) {
            throw new BusinessException("Tranzactia apartine unui cont sters si nu mai poate fi modificata");
        }
        Account oldAccount = t.getAccount();
        Long oldCategoryId = t.getCategory() == null ? null : t.getCategory().getId();
        YearMonth oldMonth = YearMonth.from(t.getDate());
        BigDecimal oldExpense = t.getType() == TransactionType.EXPENSE ? t.getAmount() : BigDecimal.ZERO;

        accountService.applyDelta(oldAccount, t.signedAmount().negate());

        Account newAccount = accountService.getEntity(request.accountId());
        if (!newAccount.getUser().getId().equals(oldAccount.getUser().getId())) {
            throw new BusinessException("Contul nou apartine altui utilizator");
        }
        t.setAccount(newAccount);
        t.setType(request.type());
        t.setAmount(Money.of(request.amount()));
        t.setDescription(trimToNull(request.description()));
        if (request.date() != null) t.setDate(request.date());
        t.setCategory(null);
        t.setAiCategorized(false);
        resolveCategory(t, request);

        accountService.applyDelta(newAccount, t.signedAmount());

        if (t.getType() == TransactionType.EXPENSE && t.getCategory() != null) {
            boolean sameBucket = Objects.equals(oldCategoryId, t.getCategory().getId())
                    && oldMonth.equals(YearMonth.from(t.getDate()));
            BigDecimal added = sameBucket ? t.getAmount().subtract(oldExpense) : t.getAmount();
            if (added.signum() > 0) budgetAlerts.checkAfterExpense(t.getCategory(), t.getDate(), added);
        }
        TransactionResponse dto = TransactionResponse.from(t);
        live.sendUpdate(newAccount.getUser().getId(), "TRANSACTION_UPDATED", dto);
        return dto;
    }

    @Transactional
    public void delete(Long id) {
        Transaction t = getEntity(id);
        if (t.getAccount().isDeleted()) {
            throw new BusinessException("Tranzactia apartine unui cont sters si nu mai poate fi modificata");
        }
        accountService.applyDelta(t.getAccount(), t.signedAmount().negate());
        transactions.delete(t);
        live.sendUpdate(t.getAccount().getUser().getId(), "TRANSACTION_DELETED", id);
    }

    private void resolveCategory(Transaction t, TransactionRequest request) {
        Long userId = t.getAccount().getUser().getId();
        if (request.categoryId() != null) {
            Category category = categoryService.getEntity(request.categoryId());
            if (!category.getUser().getId().equals(userId)) {
                throw new BusinessException("Categoria nu apartine acestui utilizator");
            }
            if (category.getType() != t.getType()) {
                throw new BusinessException("Categoria '" + category.getName() + "' este de tip " + category.getType()
                        + ", dar tranzactia este de tip " + t.getType());
            }
            t.setCategory(category);
        } else if (Boolean.TRUE.equals(request.autoCategorize()) && t.getDescription() != null) {
            CategorySuggestion s = categorizer.suggest(userId, t.getDescription(), t.getAmount(), t.getType());
            if (s.categoryId() != null) {
                t.setCategory(categoryService.getEntity(s.categoryId()));
                t.setAiCategorized(CategorizationService.SOURCE_AI.equals(s.source()));
            }
        }
    }

    private static String trimToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
