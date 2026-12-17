package com.financialassistant;

import com.financialassistant.account.AccountDtos.AccountRequest;
import com.financialassistant.account.AccountService;
import com.financialassistant.account.AccountType;
import com.financialassistant.budget.BudgetDtos.BudgetRequest;
import com.financialassistant.budget.BudgetDtos.BudgetState;
import com.financialassistant.budget.BudgetDtos.BudgetStatus;
import com.financialassistant.budget.BudgetService;
import com.financialassistant.category.CategoryDtos.CategoryResponse;
import com.financialassistant.category.CategoryService;
import com.financialassistant.common.BusinessException;
import com.financialassistant.goal.GoalDtos.ContributionRequest;
import com.financialassistant.goal.GoalDtos.GoalRequest;
import com.financialassistant.goal.GoalDtos.GoalResponse;
import com.financialassistant.goal.GoalService;
import com.financialassistant.goal.GoalStatus;
import com.financialassistant.notification.NotificationDtos.NotificationResponse;
import com.financialassistant.notification.NotificationService;
import com.financialassistant.notification.NotificationType;
import com.financialassistant.recurring.Frequency;
import com.financialassistant.recurring.RecurringDtos.ProcessResult;
import com.financialassistant.recurring.RecurringDtos.RecurringPaymentRequest;
import com.financialassistant.recurring.RecurringPaymentService;
import com.financialassistant.report.ReportDtos.MonthlyPoint;
import com.financialassistant.report.ReportDtos.MonthlyReport;
import com.financialassistant.report.ReportService;
import com.financialassistant.transaction.TransactionDtos.TransactionRequest;
import com.financialassistant.transaction.TransactionDtos.TransactionResponse;
import com.financialassistant.transaction.TransactionService;
import com.financialassistant.transaction.TransactionType;
import com.financialassistant.transfer.TransferDtos.TransferRequest;
import com.financialassistant.transfer.TransferService;
import com.financialassistant.user.UserDtos.UserRequest;
import com.financialassistant.user.UserRepository;
import com.financialassistant.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Test de integrare: porneste toata aplicatia pe o baza H2 in memorie (nu atinge MySQL-ul)
 * si verifica fluxurile principale cap-coada, inclusiv query-urile custom.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:flowdb;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.demo-data.enabled=false",
        "ollama.url=http://localhost:1" // AI indisponibil -> se testeaza si fallback-ul pe reguli
})
class FinancialFlowIntegrationTest {
    @Autowired UserService userService;
    @Autowired UserRepository userRepository;
    @Autowired AccountService accountService;
    @Autowired CategoryService categoryService;
    @Autowired TransactionService transactionService;
    @Autowired TransferService transferService;
    @Autowired BudgetService budgetService;
    @Autowired GoalService goalService;
    @Autowired RecurringPaymentService recurringService;
    @Autowired NotificationService notificationService;
    @Autowired ReportService reportService;

    Long userId;
    Long checking;
    Long savings;
    Map<String, Long> cat;
    final LocalDate today = LocalDate.now();

    @BeforeEach
    void createUser() {
        userId = userService.create(new UserRequest("Test User", UUID.randomUUID() + "@test.ro", "RON")).id();
        checking = accountService.create(new AccountRequest(userId, "Curent", AccountType.CHECKING, null, new BigDecimal("1000"))).id();
        savings = accountService.create(new AccountRequest(userId, "Economii", AccountType.SAVINGS, null, BigDecimal.ZERO)).id();
        cat = categoryService.list(userId, null).stream()
                .collect(Collectors.toMap(CategoryResponse::name, CategoryResponse::id, (a, b) -> a));
    }

    private TransactionResponse expense(String category, String amount, String description) {
        return transactionService.create(new TransactionRequest(checking, cat.get(category), TransactionType.EXPENSE,
                new BigDecimal(amount), description, today, false));
    }

    private BigDecimal balance(Long accountId) {
        return accountService.get(accountId).balance();
    }

    @Test
    void newUserGetsDefaultCategories() {
        assertTrue(cat.containsKey("Mancare"));
        assertTrue(cat.containsKey("Salariu"));
        assertEquals(14, cat.size());
    }

    @Test
    void transactionsUpdateBalance_andEditDeleteKeepItConsistent() {
        TransactionResponse t = expense("Mancare", "150", "Lidl");
        assertEquals(new BigDecimal("850.00"), balance(checking));

        transactionService.update(t.id(), new TransactionRequest(checking, cat.get("Mancare"), TransactionType.EXPENSE,
                new BigDecimal("100"), "Lidl", today, false));
        assertEquals(new BigDecimal("900.00"), balance(checking));

        transactionService.delete(t.id());
        assertEquals(new BigDecimal("1000.00"), balance(checking));
    }

    @Test
    void cannotSpendMoreThanAccountBalance() {
        assertThrows(BusinessException.class, () -> expense("Shopping", "5000", "Laptop"));
        assertEquals(new BigDecimal("1000.00"), balance(checking));
    }

    @Test
    void transferMovesMoneyAtomically() {
        transferService.create(new TransferRequest(checking, savings, new BigDecimal("300"), "economii", today));
        assertEquals(new BigDecimal("700.00"), balance(checking));
        assertEquals(new BigDecimal("300.00"), balance(savings));

        assertThrows(BusinessException.class,
                () -> transferService.create(new TransferRequest(savings, checking, new BigDecimal("999"), null, today)));
        assertEquals(new BigDecimal("300.00"), balance(savings), "transferul esuat nu modifica nimic");
    }

    @Test
    void budgetAlertsAreSentWhenCrossing80And100Percent() {
        YearMonth ym = YearMonth.now();
        budgetService.create(new BudgetRequest(userId, cat.get("Restaurante"), new BigDecimal("200"), ym.getYear(), ym.getMonthValue()));

        expense("Restaurante", "100", "pizza");   // 50% -> nicio alerta
        expense("Restaurante", "70", "sushi");    // 85% -> WARNING
        expense("Restaurante", "10", "cafea");    // 90% -> nimic nou
        expense("Restaurante", "40", "burger");   // 110% -> EXCEEDED

        List<NotificationType> types = notificationService.list(userId, false).stream()
                .map(NotificationResponse::type).toList();
        assertEquals(List.of(NotificationType.BUDGET_EXCEEDED, NotificationType.BUDGET_WARNING), types);

        BudgetStatus status = budgetService.status(userId, ym.getYear(), ym.getMonthValue()).get(0);
        assertEquals(new BigDecimal("220.00"), status.spent());
        assertEquals(BudgetState.EXCEEDED, status.state());
    }

    @Test
    void autoCategorizeFallsBackToKeywordRules() {
        TransactionResponse t = transactionService.create(new TransactionRequest(checking, null, TransactionType.EXPENSE,
                new BigDecimal("40"), "Bolt cursa centru", today, true));
        assertEquals("Transport", t.categoryName());
        assertFalse(t.aiCategorized(), "AI-ul e oprit in test, deci categoria vine din reguli");
    }

    @Test
    void goalContributionsMoveMoneyAndCompleteGoal() {
        Long goal = goalService.create(new GoalRequest(userId, "Telefon", new BigDecimal("500"), today.plusMonths(2))).id();
        goalService.contribute(goal, new ContributionRequest(checking, new BigDecimal("200"), today, null));
        GoalResponse done = goalService.contribute(goal, new ContributionRequest(checking, new BigDecimal("300"), today, null));

        assertEquals(GoalStatus.COMPLETED, done.status());
        assertEquals(new BigDecimal("500.00"), balance(checking));
        assertTrue(notificationService.list(userId, true).stream().anyMatch(n -> n.type() == NotificationType.GOAL_REACHED));

        goalService.delete(goal);
        assertEquals(new BigDecimal("1000.00"), balance(checking), "banii revin in cont la stergerea obiectivului");
    }

    @Test
    void recurringPaymentsAreProcessedWhenDue() {
        recurringService.create(new RecurringPaymentRequest(userId, checking, cat.get("Divertisment"), "Netflix",
                new BigDecimal("55"), Frequency.MONTHLY, today, true));
        ProcessResult result = recurringService.processDue(today);

        assertEquals(1, result.processed());
        assertEquals(new BigDecimal("945.00"), balance(checking));
        assertEquals(today.plusMonths(1), recurringService.list(userId).get(0).nextDueDate());
    }

    @Test
    void monthlyReportAndTrendUseCustomQueries() {
        transactionService.create(new TransactionRequest(checking, cat.get("Salariu"), TransactionType.INCOME,
                new BigDecimal("2000"), "Salariu", today, false));
        expense("Mancare", "300", "Kaufland");
        expense("Transport", "100", "Bolt");

        MonthlyReport report = reportService.monthly(userId, today.getYear(), today.getMonthValue());
        assertEquals(new BigDecimal("2000.00"), report.totalIncome());
        assertEquals(new BigDecimal("400.00"), report.totalExpense());
        assertEquals("Mancare", report.expensesByCategory().get(0).categoryName());
        assertEquals(75.0, report.expensesByCategory().get(0).percent());

        List<MonthlyPoint> trend = reportService.trend(userId, 3);
        assertEquals(3, trend.size());
        assertEquals(new BigDecimal("1600.00"), trend.get(2).net());
    }

    @Test
    void deletingUserRemovesAllTheirData() {
        expense("Mancare", "50", "Profi");
        transferService.create(new TransferRequest(checking, savings, new BigDecimal("100"), null, today));
        userService.delete(userId);
        assertFalse(userRepository.existsById(userId));
    }
}
