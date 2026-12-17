package com.financialassistant.seed;

import com.financialassistant.account.AccountDtos.AccountRequest;
import com.financialassistant.account.AccountService;
import com.financialassistant.account.AccountType;
import com.financialassistant.budget.BudgetDtos.BudgetRequest;
import com.financialassistant.budget.BudgetService;
import com.financialassistant.category.CategoryDtos.CategoryResponse;
import com.financialassistant.category.CategoryService;
import com.financialassistant.goal.GoalDtos.ContributionRequest;
import com.financialassistant.goal.GoalDtos.GoalRequest;
import com.financialassistant.goal.GoalService;
import com.financialassistant.recurring.Frequency;
import com.financialassistant.recurring.RecurringDtos.RecurringPaymentRequest;
import com.financialassistant.recurring.RecurringPaymentService;
import com.financialassistant.transaction.TransactionDtos.TransactionRequest;
import com.financialassistant.transaction.TransactionService;
import com.financialassistant.transaction.TransactionType;
import com.financialassistant.transfer.TransferDtos.TransferRequest;
import com.financialassistant.transfer.TransferService;
import com.financialassistant.user.UserDtos.UserRequest;
import com.financialassistant.user.UserRepository;
import com.financialassistant.user.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * La prima pornire (baza goala) creeaza un utilizator demo cu ~3 luni de istoric.
 * Totul trece prin servicii (nu direct in baza de date), deci soldurile, bugetele si notificarile
 * sunt consistente - exact ca si cum utilizatorul ar fi folosit aplicatia.
 */
@Slf4j
@Component
@Order(0)
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.demo-data.enabled", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {
    private final UserRepository users;
    private final UserService userService;
    private final AccountService accountService;
    private final CategoryService categoryService;
    private final TransactionService transactionService;
    private final TransferService transferService;
    private final BudgetService budgetService;
    private final GoalService goalService;
    private final RecurringPaymentService recurringService;

    @Override
    public void run(ApplicationArguments args) {
        if (users.count() > 0) return;
        log.info("Baza de date e goala - creez utilizatorul demo...");

        Long userId = userService.create(new UserRequest("Student Demo", "demo@financial.local", "RON")).id();
        Long checking = accountService.create(new AccountRequest(userId, "Cont curent", AccountType.CHECKING, "RON", new BigDecimal("2500"))).id();
        Long savings = accountService.create(new AccountRequest(userId, "Economii", AccountType.SAVINGS, "RON", new BigDecimal("4000"))).id();
        Long cash = accountService.create(new AccountRequest(userId, "Numerar", AccountType.CASH, "RON", new BigDecimal("300"))).id();
        accountService.create(new AccountRequest(userId, "Card de credit", AccountType.CREDIT_CARD, "RON", BigDecimal.ZERO));

        Map<String, Long> cat = categoryService.list(userId, null).stream()
                .collect(Collectors.toMap(CategoryResponse::name, CategoryResponse::id, (a, b) -> a));

        LocalDate today = LocalDate.now();
        YearMonth thisMonth = YearMonth.from(today);
        // bugetele lunii curente exista inainte de cheltuieli, ca sa se genereze si alerte
        Map<String, Integer> limits = Map.of("Mancare", 1100, "Restaurante", 350, "Transport", 300,
                "Divertisment", 150, "Shopping", 400, "Facturi", 450);
        for (YearMonth ym : List.of(thisMonth.minusMonths(1), thisMonth)) {
            limits.forEach((name, limit) -> budgetService.create(new BudgetRequest(userId, cat.get(name),
                    BigDecimal.valueOf(limit), ym.getYear(), ym.getMonthValue())));
        }

        Random rnd = new Random(42);
        Function<Integer, BigDecimal> money = cents -> BigDecimal.valueOf(cents, 2);
        String[] groceries = {"Lidl", "Kaufland", "Mega Image", "Profi", "Carrefour"};
        String[] food = {"Glovo - pizza", "Tazz - burger", "Restaurant cu colegii", "Shaorma", "Cafea Starbucks"};
        String[] transport = {"Bolt cursa", "Uber spre facultate", "Abonament CTP", "Benzina OMV"};
        String[] fun = {"Cinema", "Steam joc", "Concert", "Bowling"};
        String[] shopping = {"eMAG casti", "Zara tricou", "Decathlon", "Altex incarcator"};

        for (LocalDate d = today.minusDays(85); !d.isAfter(today); d = d.plusDays(1)) {
            if (d.getDayOfMonth() == 10) {
                tx(checking, cat.get("Salariu"), TransactionType.INCOME, new BigDecimal("3800"), "Salariu part-time", d);
            }
            if (d.getDayOfMonth() == 15) {
                tx(checking, cat.get("Bursa"), TransactionType.INCOME, new BigDecimal("900"), "Bursa de merit", d);
            }
            if (d.getDayOfMonth() == 18) {
                tx(checking, cat.get("Facturi"), TransactionType.EXPENSE, money.apply(12000 + rnd.nextInt(8000)), "Factura Enel", d);
                tx(checking, cat.get("Facturi"), TransactionType.EXPENSE, new BigDecimal("65"), "Digi internet", d);
            }
            if (rnd.nextInt(100) < 35) {
                tx(checking, cat.get("Mancare"), TransactionType.EXPENSE, money.apply(3000 + rnd.nextInt(17000)), pick(rnd, groceries), d);
            }
            if (rnd.nextInt(100) < 18) {
                tx(rnd.nextBoolean() ? checking : cash, cat.get("Restaurante"), TransactionType.EXPENSE,
                        money.apply(2500 + rnd.nextInt(7500)), pick(rnd, food), d);
            }
            if (rnd.nextInt(100) < 20) {
                tx(checking, cat.get("Transport"), TransactionType.EXPENSE, money.apply(1500 + rnd.nextInt(4500)), pick(rnd, transport), d);
            }
            if (rnd.nextInt(100) < 6) {
                tx(checking, cat.get("Divertisment"), TransactionType.EXPENSE, money.apply(3000 + rnd.nextInt(9000)), pick(rnd, fun), d);
            }
            if (rnd.nextInt(100) < 5) {
                tx(checking, cat.get("Shopping"), TransactionType.EXPENSE, money.apply(8000 + rnd.nextInt(25000)), pick(rnd, shopping), d);
            }
            if (rnd.nextInt(100) < 3) {
                tx(cash, cat.get("Sanatate"), TransactionType.EXPENSE, money.apply(2000 + rnd.nextInt(8000)), "Farmacie Catena", d);
            }
            if (d.getDayOfMonth() == 20) {
                transferService.create(new TransferRequest(checking, savings, new BigDecimal("500"), "Economii lunare", d));
            }
        }

        Long laptop = goalService.create(new GoalRequest(userId, "Laptop nou", new BigDecimal("5000"), today.plusMonths(5))).id();
        Long vacation = goalService.create(new GoalRequest(userId, "Vacanta de vara", new BigDecimal("3000"), LocalDate.of(today.getYear() + 1, 7, 1))).id();
        goalService.contribute(laptop, new ContributionRequest(savings, new BigDecimal("1500"), today.minusDays(40), "Primul pas"));
        goalService.contribute(laptop, new ContributionRequest(savings, new BigDecimal("700"), today.minusDays(10), null));
        goalService.contribute(vacation, new ContributionRequest(savings, new BigDecimal("600"), today.minusDays(5), null));

        // platile recurente incep in viitor (istoricul de mai sus contine deja platile trecute)
        recurringService.create(new RecurringPaymentRequest(userId, checking, cat.get("Locuinta"), "Chirie camin",
                new BigDecimal("650"), Frequency.MONTHLY, thisMonth.plusMonths(1).atDay(1), true));
        recurringService.create(new RecurringPaymentRequest(userId, checking, cat.get("Divertisment"), "Netflix",
                new BigDecimal("55"), Frequency.MONTHLY, today.plusDays(2), true));
        recurringService.create(new RecurringPaymentRequest(userId, checking, cat.get("Divertisment"), "Spotify",
                new BigDecimal("27"), Frequency.MONTHLY, today.plusDays(12), true));
        recurringService.create(new RecurringPaymentRequest(userId, checking, cat.get("Sanatate"), "Abonament sala",
                new BigDecimal("150"), Frequency.MONTHLY, today.plusDays(6), true));

        log.info("Utilizator demo creat (id={}, email=demo@financial.local)", userId);
    }

    private void tx(Long accountId, Long categoryId, TransactionType type, BigDecimal amount, String description, LocalDate date) {
        try {
            transactionService.create(new TransactionRequest(accountId, categoryId, type, amount, description, date, false));
        } catch (RuntimeException e) {
            // ex: fonduri insuficiente pe numerar - in viata reala cheltuiala nu s-ar fi putut face
            log.debug("Tranzactie demo sarita: {}", e.getMessage());
        }
    }

    private static String pick(Random rnd, String[] options) {
        return options[rnd.nextInt(options.length)];
    }
}
