package com.financialassistant.report;

import com.financialassistant.account.AccountDtos.AccountResponse;
import com.financialassistant.account.AccountRepository;
import com.financialassistant.budget.BudgetDtos.BudgetState;
import com.financialassistant.budget.BudgetDtos.BudgetStatus;
import com.financialassistant.budget.BudgetService;
import com.financialassistant.common.BusinessException;
import com.financialassistant.common.Money;
import com.financialassistant.goal.GoalContribution;
import com.financialassistant.goal.GoalContributionRepository;
import com.financialassistant.goal.GoalService;
import com.financialassistant.goal.GoalStatus;
import com.financialassistant.notification.NotificationRepository;
import com.financialassistant.recurring.RecurringPaymentService;
import com.financialassistant.report.ReportDtos.*;
import com.financialassistant.transaction.Transaction;
import com.financialassistant.transaction.TransactionDtos.TransactionResponse;
import com.financialassistant.transaction.TransactionRepository;
import com.financialassistant.transaction.TransactionRepository.MonthlyTotalsView;
import com.financialassistant.transaction.TransactionType;
import com.financialassistant.user.User;
import com.financialassistant.user.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ReportService {
    private static final String UNCATEGORIZED = "Necategorizat";

    private final TransactionRepository transactions;
    private final AccountRepository accounts;
    private final GoalContributionRepository contributions;
    private final NotificationRepository notifications;
    private final UserService userService;
    private final BudgetService budgetService;
    private final GoalService goalService;
    private final RecurringPaymentService recurringService;

    /** Raport lunar: venituri, cheltuieli, rata de economisire, pe categorii, comparatie cu luna trecuta. */
    @Transactional(readOnly = true)
    public MonthlyReport monthly(Long userId, int year, int month) {
        User user = userService.getEntity(userId);
        YearMonth ym = YearMonth.of(year, month);
        LocalDate from = ym.atDay(1), to = ym.atEndOfMonth();

        BigDecimal income = Money.of(transactions.sumByType(userId, TransactionType.INCOME, from, to));
        BigDecimal expense = Money.of(transactions.sumByType(userId, TransactionType.EXPENSE, from, to));
        BigDecimal net = income.subtract(expense);
        double savingsRate = Money.percent(net, income);

        YearMonth prev = ym.minusMonths(1);
        BigDecimal prevExpense = Money.of(transactions.sumByType(userId, TransactionType.EXPENSE, prev.atDay(1), prev.atEndOfMonth()));
        Double change = prevExpense.signum() == 0 ? null : Money.percent(expense.subtract(prevExpense), prevExpense);

        List<TransactionResponse> largest = transactions.largestExpenses(userId, from, to, Limit.of(5)).stream()
                .map(TransactionResponse::from).toList();

        return new MonthlyReport(year, month, user.getCurrency(), income, expense, net, savingsRate, prevExpense, change,
                shares(transactions.totalsByCategory(userId, TransactionType.EXPENSE, from, to), expense),
                shares(transactions.totalsByCategory(userId, TransactionType.INCOME, from, to), income),
                largest);
    }

    /** Evolutia veniturilor si cheltuielilor pe ultimele N luni (lunile fara tranzactii apar cu 0). */
    @Transactional(readOnly = true)
    public List<MonthlyPoint> trend(Long userId, int months) {
        userService.getEntity(userId);
        if (months < 1 || months > 36) throw new BusinessException("months trebuie sa fie intre 1 si 36");
        YearMonth start = YearMonth.now().minusMonths(months - 1L);
        Map<YearMonth, MonthlyTotalsView> byMonth = new HashMap<>();
        for (MonthlyTotalsView v : transactions.monthlyTotals(userId, start.atDay(1))) {
            byMonth.put(YearMonth.of(v.getYr().intValue(), v.getMon().intValue()), v);
        }
        List<MonthlyPoint> result = new ArrayList<>();
        for (int i = 0; i < months; i++) {
            YearMonth ym = start.plusMonths(i);
            MonthlyTotalsView v = byMonth.get(ym);
            BigDecimal inc = Money.of(v == null ? null : v.getIncome());
            BigDecimal exp = Money.of(v == null ? null : v.getExpense());
            result.add(new MonthlyPoint(ym.getYear(), ym.getMonthValue(), inc, exp, inc.subtract(exp)));
        }
        return result;
    }

    /**
     * Evolutia averii totale zi de zi. Pornim de la soldul de azi si mergem inapoi in timp,
     * scazand efectul tranzactiilor si al contributiilor la obiective din fiecare zi.
     * (Transferurile intre conturi proprii nu schimba totalul.)
     */
    @Transactional(readOnly = true)
    public List<BalancePoint> balanceHistory(Long userId, LocalDate from, LocalDate to) {
        userService.getEntity(userId);
        LocalDate today = LocalDate.now();
        if (to == null || to.isAfter(today)) to = today;
        if (from == null) from = to.minusDays(29);
        if (from.isAfter(to)) throw new BusinessException("Data de inceput trebuie sa fie inainte de data de sfarsit");
        if (ChronoUnit.DAYS.between(from, to) > 366) throw new BusinessException("Intervalul maxim este de un an");

        Map<LocalDate, BigDecimal> netByDay = new HashMap<>();
        for (Transaction t : transactions.findByAccountUserIdAndDateAfter(userId, from)) {
            netByDay.merge(t.getDate(), t.signedAmount(), BigDecimal::add);
        }
        for (GoalContribution c : contributions.findByAccountUserIdAndDateAfter(userId, from)) {
            netByDay.merge(c.getDate(), c.getAmount().negate(), BigDecimal::add);
        }

        BigDecimal balance = Money.nz(accounts.totalBalance(userId));
        // daca exista tranzactii cu data in viitor, le scoatem ca sa obtinem soldul de "azi"
        for (Map.Entry<LocalDate, BigDecimal> e : netByDay.entrySet()) {
            if (e.getKey().isAfter(today)) balance = balance.subtract(e.getValue());
        }
        Deque<BalancePoint> points = new ArrayDeque<>();
        for (LocalDate d = today; !d.isBefore(from); d = d.minusDays(1)) {
            if (!d.isAfter(to)) points.addFirst(new BalancePoint(d, Money.of(balance)));
            balance = balance.subtract(netByDay.getOrDefault(d, BigDecimal.ZERO));
        }
        return new ArrayList<>(points);
    }

    /** Tot ce are nevoie ecranul principal (web si mobil) intr-un singur apel. */
    @Transactional(readOnly = true)
    public Dashboard dashboard(Long userId) {
        User user = userService.getEntity(userId);
        YearMonth ym = YearMonth.now();
        LocalDate from = ym.atDay(1), to = ym.atEndOfMonth();
        BigDecimal income = Money.of(transactions.sumByType(userId, TransactionType.INCOME, from, to));
        BigDecimal expense = Money.of(transactions.sumByType(userId, TransactionType.EXPENSE, from, to));
        List<BudgetStatus> budgets = budgetService.status(userId, ym.getYear(), ym.getMonthValue());

        return new Dashboard(user.getId(), user.getFullName(), user.getCurrency(),
                Money.of(accounts.totalBalance(userId)),
                accounts.findByUserIdAndDeletedFalseOrderByName(userId).stream().map(AccountResponse::from).toList(),
                income, expense, income.subtract(expense),
                budgets,
                budgets.stream().filter(b -> b.state() == BudgetState.WARNING).count(),
                budgets.stream().filter(b -> b.state() == BudgetState.EXCEEDED).count(),
                goalService.list(userId, GoalStatus.ACTIVE),
                recurringService.upcoming(userId, 7),
                notifications.countByUserIdAndReadFalse(userId),
                transactions.findTop10ByAccountUserIdOrderByDateDescIdDesc(userId).stream()
                        .map(TransactionResponse::from).toList());
    }

    private static List<CategoryShare> shares(List<CategoryTotal> totals, BigDecimal grandTotal) {
        return totals.stream()
                .map(t -> new CategoryShare(t.categoryId(),
                        t.categoryName() == null ? UNCATEGORIZED : t.categoryName(),
                        t.color() == null ? "#BDBDBD" : t.color(),
                        Money.of(t.total()), t.count(), Money.percent(t.total(), grandTotal)))
                .toList();
    }
}
