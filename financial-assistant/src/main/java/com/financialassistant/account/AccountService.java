package com.financialassistant.account;

import com.financialassistant.account.AccountDtos.AccountRequest;
import com.financialassistant.account.AccountDtos.AccountResponse;
import com.financialassistant.common.BusinessException;
import com.financialassistant.common.Money;
import com.financialassistant.common.NotFoundException;
import com.financialassistant.goal.GoalContributionRepository;
import com.financialassistant.notification.LiveUpdatePublisher;
import com.financialassistant.recurring.RecurringPaymentRepository;
import com.financialassistant.transaction.TransactionRepository;
import com.financialassistant.transfer.TransferRepository;
import com.financialassistant.user.User;
import com.financialassistant.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AccountService {
    private final AccountRepository accounts;
    private final TransactionRepository transactions;
    private final TransferRepository transfers;
    private final RecurringPaymentRepository recurringPayments;
    private final GoalContributionRepository contributions;
    private final UserService userService;
    private final LiveUpdatePublisher live;

    public Account getEntity(Long id) {
        return accounts.findById(id)
                .filter(a -> !a.isDeleted()) // un cont sters nu mai poate fi folosit pentru operatii noi
                .orElseThrow(() -> new NotFoundException("Contul", id));
    }

    @Transactional(readOnly = true)
    public List<AccountResponse> list(Long userId, AccountType type) {
        userService.getEntity(userId);
        List<Account> result = type == null
                ? accounts.findByUserIdAndDeletedFalseOrderByName(userId)
                : accounts.findByUserIdAndTypeAndDeletedFalseOrderByName(userId, type);
        return result.stream().map(AccountResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public AccountResponse get(Long id) {
        return AccountResponse.from(getEntity(id));
    }

    @Transactional
    public AccountResponse create(AccountRequest request) {
        User user = userService.getEntity(request.userId());
        BigDecimal initial = Money.of(request.initialBalance());
        if (initial.signum() < 0 && !request.type().allowsNegativeBalance()) {
            throw new BusinessException("Doar cardurile de credit pot avea sold initial negativ");
        }
        Account account = new Account();
        account.setUser(user);
        account.setName(request.name().trim());
        account.setType(request.type());
        account.setCurrency(request.currency() == null || request.currency().isBlank() ? user.getCurrency() : request.currency());
        account.setBalance(initial);
        AccountResponse dto = AccountResponse.from(accounts.save(account));
        live.sendUpdate(user.getId(), "ACCOUNT_CREATED", dto);
        return dto;
    }

    @Transactional
    public AccountResponse update(Long id, AccountRequest request) {
        Account account = getEntity(id);
        if (!account.getUser().getId().equals(request.userId())) {
            throw new BusinessException("Contul nu apartine utilizatorului " + request.userId());
        }
        if (account.getBalance().signum() < 0 && !request.type().allowsNegativeBalance()) {
            throw new BusinessException("Contul are sold negativ, deci poate fi doar de tip CREDIT_CARD");
        }
        account.setName(request.name().trim());
        account.setType(request.type());
        if (request.currency() != null && !request.currency().isBlank()) account.setCurrency(request.currency());
        AccountResponse dto = AccountResponse.from(account);
        live.sendUpdate(account.getUser().getId(), "ACCOUNT_UPDATED", dto);
        return dto;
    }

    /** Un cont se poate sterge doar cu soldul 0. Istoricul lui ramane, iar platile lui recurente se opresc. */
    @Transactional
    public void delete(Long id) {
        Account account = getEntity(id);
        if (account.getBalance().signum() != 0) {
            throw BusinessException.conflict("Contul '" + account.getName() + "' se poate sterge doar cand are soldul 0 (sold actual: "
                    + account.getBalance() + " " + account.getCurrency() + ")");
        }
        account.setDeleted(true);
        recurringPayments.deactivateByAccountId(id);
        live.sendUpdate(account.getUser().getId(), "ACCOUNT_DELETED", id);
    }

    public boolean canApply(Account account, BigDecimal delta) {
        return account.getType().allowsNegativeBalance() || account.getBalance().add(delta).signum() >= 0;
    }

    /**
     * Singurul loc din aplicatie care modifica soldul unui cont.
     * Pozitiv = intrare de bani, negativ = iesire. Verifica fondurile pentru conturile fara credit.
     */
    public void applyDelta(Account account, BigDecimal delta) {
        if (!canApply(account, delta)) {
            throw new BusinessException("Fonduri insuficiente in contul '" + account.getName() + "' (sold: "
                    + account.getBalance() + " " + account.getCurrency() + ")");
        }
        account.setBalance(Money.of(account.getBalance().add(delta)));
    }
}
