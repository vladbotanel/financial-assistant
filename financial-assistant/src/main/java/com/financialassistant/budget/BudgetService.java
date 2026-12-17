package com.financialassistant.budget;

import com.financialassistant.budget.BudgetDtos.*;
import com.financialassistant.category.Category;
import com.financialassistant.category.CategoryService;
import com.financialassistant.common.BusinessException;
import com.financialassistant.common.Money;
import com.financialassistant.common.NotFoundException;
import com.financialassistant.transaction.TransactionRepository;
import com.financialassistant.transaction.TransactionType;
import com.financialassistant.user.User;
import com.financialassistant.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BudgetService {
    static final double WARNING_PERCENT = 80.0;

    private final BudgetRepository budgets;
    private final TransactionRepository transactions;
    private final CategoryService categoryService;
    private final UserService userService;

    @Transactional(readOnly = true)
    public List<BudgetResponse> list(Long userId, Integer year, Integer month) {
        userService.getEntity(userId);
        List<Budget> result = (year != null && month != null)
                ? budgets.findByUserIdAndYearAndMonthOrderByCategoryName(userId, year, month)
                : budgets.findByUserIdOrderByYearDescMonthDesc(userId);
        return result.stream().map(BudgetResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BudgetResponse get(Long id) {
        return BudgetResponse.from(getEntity(id));
    }

    @Transactional
    public BudgetResponse create(BudgetRequest request) {
        User user = userService.getEntity(request.userId());
        Category category = validCategory(request.categoryId(), user.getId());
        if (budgets.existsByCategoryIdAndYearAndMonth(category.getId(), request.year(), request.month())) {
            throw BusinessException.conflict("Exista deja un buget pentru '" + category.getName() + "' in "
                    + request.month() + "/" + request.year());
        }
        Budget b = new Budget();
        b.setUser(user);
        b.setCategory(category);
        b.setLimitAmount(Money.of(request.limitAmount()));
        b.setYear(request.year());
        b.setMonth(request.month());
        return BudgetResponse.from(budgets.save(b));
    }

    @Transactional
    public BudgetResponse update(Long id, BudgetRequest request) {
        Budget b = getEntity(id);
        Category category = validCategory(request.categoryId(), b.getUser().getId());
        if (budgets.existsByCategoryIdAndYearAndMonthAndIdNot(category.getId(), request.year(), request.month(), id)) {
            throw BusinessException.conflict("Exista deja un buget pentru '" + category.getName() + "' in "
                    + request.month() + "/" + request.year());
        }
        b.setCategory(category);
        b.setLimitAmount(Money.of(request.limitAmount()));
        b.setYear(request.year());
        b.setMonth(request.month());
        return BudgetResponse.from(b);
    }

    @Transactional
    public void delete(Long id) {
        budgets.delete(getEntity(id));
    }

    /** Operatie complexa: pentru fiecare buget al lunii calculeaza cheltuit / ramas / procent / stare. */
    @Transactional(readOnly = true)
    public List<BudgetStatus> status(Long userId, int year, int month) {
        userService.getEntity(userId);
        YearMonth ym = YearMonth.of(year, month);
        return budgets.findByUserIdAndYearAndMonthOrderByCategoryName(userId, year, month).stream()
                .map(b -> statusOf(b, ym))
                .toList();
    }

    BudgetStatus statusOf(Budget b, YearMonth ym) {
        BigDecimal spent = Money.of(transactions.sumExpensesForCategory(b.getCategory().getId(), ym.atDay(1), ym.atEndOfMonth()));
        double percent = Money.percent(spent, b.getLimitAmount());
        BudgetState state = percent >= 100 ? BudgetState.EXCEEDED : percent >= WARNING_PERCENT ? BudgetState.WARNING : BudgetState.OK;
        return new BudgetStatus(b.getId(), b.getCategory().getId(), b.getCategory().getName(), b.getCategory().getColor(),
                b.getLimitAmount(), spent, Money.of(b.getLimitAmount().subtract(spent)), percent, state);
    }

    /** Operatie complexa: copiaza bugetele dintr-o luna in alta (le sare pe cele care exista deja). */
    @Transactional
    public List<BudgetResponse> copy(CopyBudgetsRequest request) {
        User user = userService.getEntity(request.userId());
        List<BudgetResponse> created = new ArrayList<>();
        for (Budget source : budgets.findByUserIdAndYearAndMonthOrderByCategoryName(user.getId(), request.fromYear(), request.fromMonth())) {
            if (budgets.existsByCategoryIdAndYearAndMonth(source.getCategory().getId(), request.toYear(), request.toMonth())) {
                continue;
            }
            Budget b = new Budget();
            b.setUser(user);
            b.setCategory(source.getCategory());
            b.setLimitAmount(source.getLimitAmount());
            b.setYear(request.toYear());
            b.setMonth(request.toMonth());
            created.add(BudgetResponse.from(budgets.save(b)));
        }
        return created;
    }

    private Category validCategory(Long categoryId, Long userId) {
        Category category = categoryService.getEntity(categoryId);
        if (!category.getUser().getId().equals(userId)) {
            throw new BusinessException("Categoria nu apartine acestui utilizator");
        }
        if (category.getType() != TransactionType.EXPENSE) {
            throw new BusinessException("Bugetele se pot seta doar pe categorii de cheltuieli");
        }
        return category;
    }

    private Budget getEntity(Long id) {
        return budgets.findById(id).orElseThrow(() -> new NotFoundException("Bugetul", id));
    }
}
