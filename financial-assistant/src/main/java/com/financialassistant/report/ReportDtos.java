package com.financialassistant.report;

import com.financialassistant.account.AccountDtos.AccountResponse;
import com.financialassistant.budget.BudgetDtos.BudgetStatus;
import com.financialassistant.goal.GoalDtos.GoalResponse;
import com.financialassistant.recurring.RecurringDtos.RecurringPaymentResponse;
import com.financialassistant.transaction.TransactionDtos.TransactionResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class ReportDtos {
    private ReportDtos() {
    }

    public record CategoryShare(Long categoryId, String categoryName, String color, BigDecimal total, long count,
                                double percent) {
    }

    public record MonthlyReport(int year, int month, String currency,
                                BigDecimal totalIncome, BigDecimal totalExpense, BigDecimal net, double savingsRate,
                                BigDecimal previousMonthExpense, Double expenseChangePercent,
                                List<CategoryShare> expensesByCategory, List<CategoryShare> incomeByCategory,
                                List<TransactionResponse> largestExpenses) {
    }

    public record MonthlyPoint(int year, int month, BigDecimal income, BigDecimal expense, BigDecimal net) {
    }

    public record BalancePoint(LocalDate date, BigDecimal balance) {
    }

    public record Dashboard(Long userId, String fullName, String currency, BigDecimal totalBalance,
                            List<AccountResponse> accounts,
                            BigDecimal monthIncome, BigDecimal monthExpense, BigDecimal monthNet,
                            List<BudgetStatus> budgets, long budgetsInWarning, long budgetsExceeded,
                            List<GoalResponse> activeGoals,
                            List<RecurringPaymentResponse> upcomingPayments,
                            long unreadNotifications,
                            List<TransactionResponse> recentTransactions) {
    }
}
