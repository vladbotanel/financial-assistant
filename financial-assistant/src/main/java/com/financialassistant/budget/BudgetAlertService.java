package com.financialassistant.budget;

import com.financialassistant.category.Category;
import com.financialassistant.common.Money;
import com.financialassistant.notification.NotificationService;
import com.financialassistant.notification.NotificationType;
import com.financialassistant.transaction.TransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Dupa fiecare cheltuiala verifica daca bugetul categoriei a trecut pragul de 80% sau 100%
 * si, daca da, trimite o notificare live (WebSocket). Alerta se trimite o singura data, in momentul
 * in care pragul e depasit (nu la fiecare cheltuiala de dupa).
 */
@Service
@RequiredArgsConstructor
public class BudgetAlertService {
    private final BudgetRepository budgets;
    private final TransactionRepository transactions;
    private final NotificationService notifications;

    @Transactional
    public void checkAfterExpense(Category category, LocalDate date, BigDecimal addedAmount) {
        YearMonth ym = YearMonth.from(date);
        budgets.findByCategoryIdAndYearAndMonth(category.getId(), ym.getYear(), ym.getMonthValue()).ifPresent(budget -> {
            BigDecimal spentNow = Money.nz(transactions.sumExpensesForCategory(category.getId(), ym.atDay(1), ym.atEndOfMonth()));
            BigDecimal spentBefore = spentNow.subtract(addedAmount);
            double before = Money.percent(spentBefore, budget.getLimitAmount());
            double now = Money.percent(spentNow, budget.getLimitAmount());

            if (now >= 100 && before < 100) {
                notifications.notify(budget.getUser(), NotificationType.BUDGET_EXCEEDED,
                        "Buget depasit: " + category.getName(),
                        String.format("Ai cheltuit %s din %s %s pe '%s' in %02d/%d (%.0f%%).",
                                Money.of(spentNow), budget.getLimitAmount(), budget.getUser().getCurrency(),
                                category.getName(), ym.getMonthValue(), ym.getYear(), now));
            } else if (now >= BudgetService.WARNING_PERCENT && before < BudgetService.WARNING_PERCENT) {
                notifications.notify(budget.getUser(), NotificationType.BUDGET_WARNING,
                        "Aproape de limita: " + category.getName(),
                        String.format("Ai folosit %.0f%% din bugetul pentru '%s' (%s din %s %s). Mai ai %s.",
                                now, category.getName(), Money.of(spentNow), budget.getLimitAmount(),
                                budget.getUser().getCurrency(), Money.of(budget.getLimitAmount().subtract(spentNow))));
            }
        });
    }
}
