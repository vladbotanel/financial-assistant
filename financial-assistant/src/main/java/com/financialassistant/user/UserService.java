package com.financialassistant.user;

import com.financialassistant.account.AccountRepository;
import com.financialassistant.auth.AuthTokenRepository;
import com.financialassistant.budget.BudgetRepository;
import com.financialassistant.category.CategoryService;
import com.financialassistant.common.BusinessException;
import com.financialassistant.common.NotFoundException;
import com.financialassistant.goal.GoalContributionRepository;
import com.financialassistant.goal.SavingsGoalRepository;
import com.financialassistant.notification.NotificationRepository;
import com.financialassistant.recurring.RecurringPaymentRepository;
import com.financialassistant.transaction.TransactionRepository;
import com.financialassistant.transfer.TransferRepository;
import com.financialassistant.user.UserDtos.UserRequest;
import com.financialassistant.user.UserDtos.UserResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository users;
    private final AccountRepository accounts;
    private final TransactionRepository transactions;
    private final TransferRepository transfers;
    private final BudgetRepository budgets;
    private final SavingsGoalRepository goals;
    private final GoalContributionRepository contributions;
    private final RecurringPaymentRepository recurringPayments;
    private final NotificationRepository notifications;
    private final CategoryService categoryService;
    private final AuthTokenRepository tokens;
    private final PasswordEncoder passwordEncoder;

    public User getEntity(Long id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("Utilizatorul", id));
    }

    @Transactional(readOnly = true)
    public List<UserResponse> list() {
        return users.findAll().stream().map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long id) {
        return UserResponse.from(getEntity(id));
    }

    /** Creeaza utilizatorul si ii genereaza automat categoriile implicite (Mancare, Transport, Salariu...). */
    @Transactional
    public UserResponse create(UserRequest request) {
        if (users.existsByEmailIgnoreCase(request.email())) {
            throw BusinessException.conflict("Exista deja un utilizator cu emailul " + request.email());
        }
        User user = new User();
        apply(user, request);
        user.setRole(request.role() == null ? Role.USER : request.role());
        user = users.save(user);
        categoryService.createDefaults(user);
        return UserResponse.from(user);
    }

    @Transactional
    public UserResponse update(Long id, UserRequest request) {
        User user = getEntity(id);
        if (users.existsByEmailIgnoreCaseAndIdNot(request.email(), id)) {
            throw BusinessException.conflict("Exista deja un utilizator cu emailul " + request.email());
        }
        if (request.role() != null && request.role() != user.getRole()) {
            if (user.getRole() == Role.ADMIN && users.countByRole(Role.ADMIN) <= 1) {
                throw BusinessException.conflict("Trebuie sa ramana cel putin un administrator");
            }
            user.setRole(request.role());
        }
        apply(user, request);
        return UserResponse.from(user);
    }

    /** Sterge utilizatorul impreuna cu toate datele lui, in ordinea impusa de cheile straine. */
    @Transactional
    public void delete(Long id) {
        User user = getEntity(id);
        if (user.getRole() == Role.ADMIN && users.countByRole(Role.ADMIN) <= 1) {
            throw new BusinessException(HttpStatus.CONFLICT, "Ultimul administrator nu poate fi sters");
        }
        tokens.deleteByUserId(id);
        notifications.deleteByUserId(id);
        contributions.deleteByUserId(id);
        goals.deleteByUserId(id);
        budgets.deleteByUserId(id);
        transactions.deleteByUserId(id);
        recurringPayments.deleteByUserId(id);
        transfers.deleteByUserId(id);
        accounts.deleteByUserId(id);
        categoryService.deleteAllForUser(id);
        users.delete(user);
    }

    private void apply(User user, UserRequest request) {
        if (request.password() != null && !request.password().isBlank()) {
            user.setPasswordHash(passwordEncoder.encode(request.password()));
        }
        user.setFullName(request.fullName().trim());
        user.setEmail(request.email().trim().toLowerCase());
        user.setCurrency(request.currency() == null || request.currency().isBlank() ? "RON" : request.currency());
    }
}
