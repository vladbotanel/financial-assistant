package com.financialassistant.ai;

import com.financialassistant.ai.OllamaClient.ChatResult;
import com.financialassistant.ai.OllamaClient.Message;
import com.financialassistant.budget.BudgetDtos.BudgetStatus;
import com.financialassistant.category.CategoryRepository;
import com.financialassistant.goal.GoalDtos.GoalResponse;
import com.financialassistant.report.ReportDtos.CategoryShare;
import com.financialassistant.report.ReportDtos.Dashboard;
import com.financialassistant.report.ReportDtos.MonthlyReport;
import com.financialassistant.report.ReportService;
import com.financialassistant.transaction.TransactionDtos.TransactionResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Functiile AI ale asistentului:
 * - analiza lunara in limbaj natural (observatii + sfaturi)
 * - chat care raspunde la intrebari despre finantele utilizatorului
 *
 * Spre deosebire de a trimite toata baza de date in prompt, trimitem modelului doar un REZUMAT
 * calculat de server (totaluri, categorii, bugete), ca sa incapa in context si sa fie corect numeric.
 */
@Service
@RequiredArgsConstructor
public class AiService {
    private static final String NO_ADVICE_RULE =
            "Nu da recomandari de investitii (actiuni, crypto etc.); te ocupi doar de buget, cheltuieli si economisire.";
    /** Inceputuri tipice de continuare a unei discutii ("si in noiembrie?", "de ce?", "explica mai pe larg"). */
    private static final Pattern FOLLOW_UP = Pattern.compile(
            "^(si|dar|de ce|deci|atunci|explica|detaliaz|mai|ok|da|nu|adica|cum asa|ce inseamna|in|pe|la|fata de)([^a-z]|$)");
    static final String OFF_TOPIC_REPLY = "Pot raspunde doar la intrebari despre finantele tale.";

    /**
     * Radacini de cuvinte care arata ca o intrebare e despre bani. Modelul de 1B nu respecta sigur regula
     * "raspunde doar despre finante", asa ca filtrul principal e facut in Java, inainte sa ajunga la model.
     */
    private static final Pattern FINANCE_WORDS = Pattern.compile("(^|[^a-z])(" + String.join("|", List.of(
            "bani", "ban", "cheltui", "chelt", "castig", "venit", "incas", "buget", "econom", "cont", "sold",
            "plat", "factur", "tranzact", "categori", "lei", "ron", "euro", "cost", "pret", "obiectiv",
            "abonament", "salari", "bursa", "card", "credit", "datori", "imprumut", "rata", "rate", "suma", "sume",
            "total", "raport", "luna", "lunar", "saptaman", "chirie", "cumpar", "scump", "ieftin", "finant", "financ",
            "invest", "actiuni", "crypto", "bitcoin", "depozit", "dobanz", "transfer", "recurent", "rezum", "analiz",
            "sfat", "ramas", "depas", "incadr", "limit", "aloc", "risip", "salut", "buna", "hello", "multum", "mersi", "ajut")) + ")");

    public record InsightsResponse(int year, int month, String text, String model, LocalDateTime generatedAt) {
    }

    public record ChatMessage(String role, String content) {
    }

    public record ChatResponse(String reply, int contextUsed, int contextSize) {
    }

    private final OllamaClient ollama;
    private final ReportService reports;
    private final CategoryRepository categories;
    private final Map<Long, Integer> lastContextUsed = new ConcurrentHashMap<>();

    public InsightsResponse insights(Long userId, int year, int month) {
        MonthlyReport current = reports.monthly(userId, year, month);
        YearMonth prev = YearMonth.of(year, month).minusMonths(1);
        MonthlyReport previous = reports.monthly(userId, prev.getYear(), prev.getMonthValue());

        String system = """
                Esti un asistent financiar personal. Scrii in limba romana, concis si prietenos.
                Primesti datele financiare ale utilizatorului, cu comparatiile fata de luna anterioara DEJA CALCULATE.
                Scrie exact doua sectiuni scurte:
                Observatii: 3 puncte, fiecare cu o cifra copiata exact din date.
                Sfaturi: exact 2 puncte practice pentru luna urmatoare, doar pentru categoriile cu cele mai mari cheltuieli
                din luna analizata (nu pentru categoriile pe care nu s-a cheltuit nimic).
                Nu calcula si nu inventa procente sau sume noi - foloseste doar ce scrie in date. Maxim 10 randuri. %s
                """.formatted(NO_ADVICE_RULE);
        String data = describe(current) + "\nComparatie pe categorii (luna analizata vs luna anterioara):\n"
                + compareCategories(current, previous);

        ChatResult result = ollama.chat(List.of(Message.system(system), Message.user(data)), 0.2);
        lastContextUsed.put(userId, result.totalTokens());
        return new InsightsResponse(year, month, result.content(), ollama.getModel(), LocalDateTime.now());
    }

    /**
     * Chat cu istoric. Comenzi speciale (ca in proiectul de exemplu):
     * /usage   - cat din contextul modelului a fost folosit la ultimul mesaj
     * /summary - rezumatul conversatiei de pana acum
     */
    public ChatResponse chat(Long userId, String message, List<ChatMessage> history) {
        String prompt = message == null ? "" : message.trim();
        List<ChatMessage> safeHistory = history == null ? List.of() : history;
        int used = lastContextUsed.getOrDefault(userId, 0);

        if (prompt.equals("/usage")) {
            return new ChatResponse("Context folosit: " + used + " / " + ollama.getContextSize() + " tokeni ("
                    + (used * 100 / ollama.getContextSize()) + "%)", used, ollama.getContextSize());
        }

        List<Message> messages = new ArrayList<>();
        if (prompt.equals("/summary")) {
            safeHistory.forEach(h -> messages.add(new Message(h.role(), h.content())));
            messages.add(Message.user("Rezuma conversatia de mai sus in 3-5 propozitii, in romana."));
        } else {
            // intrebarile care nu sunt despre bani sunt refuzate inainte sa ajunga la model; exceptie: continuarile
            // scurte dintr-o conversatie deja pornita ("si de ce?", "dar in noiembrie?")
            boolean shortFollowUp = !safeHistory.isEmpty() && prompt.split("\\s+").length <= 6
                    && FOLLOW_UP.matcher(CategorizationService.normalize(prompt)).find();
            if (!shortFollowUp && !isAboutFinances(userId, prompt)) {
                return new ChatResponse(OFF_TOPIC_REPLY, used, ollama.getContextSize());
            }
            messages.add(Message.system(chatSystemPrompt(userId)));
            safeHistory.forEach(h -> messages.add(new Message(h.role(), h.content())));
            messages.add(Message.user(prompt + "\n\n(Foloseste doar cifrele din datele primite.)"));
        }
        ChatResult result = ollama.chat(messages, 0.3);
        lastContextUsed.put(userId, result.totalTokens());
        return new ChatResponse(result.content(), result.totalTokens(), ollama.getContextSize());
    }

    /** Intrebarea contine un cuvant financiar sau numele unei categorii a utilizatorului ("cat am dat pe Transport?"). */
    boolean isAboutFinances(Long userId, String question) {
        String text = CategorizationService.normalize(question);
        if (FINANCE_WORDS.matcher(text).find()) return true;
        return categories.findByUserIdOrderByName(userId).stream()
                .map(c -> CategorizationService.normalize(c.getName()))
                .anyMatch(text::contains);
    }

    public Map<String, Object> status() {
        return Map.of("available", ollama.isAvailable(), "model", ollama.getModel(), "contextSize", ollama.getContextSize());
    }

    private String chatSystemPrompt(Long userId) {
        Dashboard d = reports.dashboard(userId);
        YearMonth now = YearMonth.now();
        MonthlyReport month = reports.monthly(userId, now.getYear(), now.getMonthValue());
        String cur = d.currency();

        StringBuilder sb = new StringBuilder();
        sb.append("Esti asistentul financiar personal al lui ").append(d.fullName())
                .append(". Mai jos sunt datele lui financiare.\n\n")
                .append("Data de azi: ").append(java.time.LocalDate.now()).append("\n")
                .append("Sold total: ").append(d.totalBalance()).append(' ').append(cur).append("\nConturi:\n");
        d.accounts().forEach(a -> sb.append("- ").append(a.name()).append(" (").append(a.type()).append("): ")
                .append(a.balance()).append(' ').append(a.currency()).append('\n'));
        sb.append("\nLuna curenta:\n").append(describe(month));
        if (!d.budgets().isEmpty()) {
            // concluzia e calculata in Java, ca modelul sa nu trebuiasca sa compare zeci de cifre
            List<String> over = d.budgets().stream().filter(b -> b.remaining().signum() < 0)
                    .map(BudgetStatus::categoryName).toList();
            List<String> close = d.budgets().stream().filter(b -> b.remaining().signum() >= 0 && b.percentUsed() >= 80)
                    .map(BudgetStatus::categoryName).toList();
            sb.append("\nRezumat bugete: ").append(over.isEmpty()
                            ? "toate cele " + d.budgets().size() + " bugete sunt in limita"
                            : "bugete DEPASITE: " + String.join(", ", over))
                    .append(close.isEmpty() ? "" : "; aproape de limita (peste 80%): " + String.join(", ", close))
                    .append('\n');
            sb.append("Bugete luna aceasta:\n");
            for (BudgetStatus b : d.budgets()) {
                sb.append("- ").append(b.categoryName()).append(": buget ").append(b.limitAmount())
                        .append(", cheltuit ").append(b.spent()).append(", ramas ").append(b.remaining())
                        .append(" (").append(b.percentUsed()).append("% folosit)\n");
            }
        }
        if (!d.activeGoals().isEmpty()) {
            sb.append("\nObiective de economisire:\n");
            for (GoalResponse g : d.activeGoals()) {
                sb.append("- ").append(g.name()).append(": ").append(g.currentAmount()).append(" din ").append(g.targetAmount())
                        .append(g.deadline() == null ? "" : ", termen " + g.deadline())
                        .append(g.monthlyNeeded() == null ? "" : ", necesar lunar " + g.monthlyNeeded()).append('\n');
            }
        }
        if (!d.upcomingPayments().isEmpty()) {
            sb.append("\nPlati in urmatoarele 7 zile:\n");
            d.upcomingPayments().forEach(p -> sb.append("- ").append(p.name()).append(": ").append(p.amount())
                    .append(" pe ").append(p.nextDueDate()).append('\n'));
        }
        sb.append("\nUltimele tranzactii:\n");
        for (TransactionResponse t : d.recentTransactions()) {
            sb.append("- ").append(t.date()).append(' ').append(t.type() == com.financialassistant.transaction.TransactionType.INCOME ? "+" : "-")
                    .append(t.amount()).append(' ').append(t.description() == null ? "" : t.description())
                    .append(" [").append(t.categoryName() == null ? "necategorizat" : t.categoryName()).append("]\n");
        }
        // instructiunile la final, chiar inainte de intrebare: modelele mici tin minte mai bine ce au citit ultimul
        sb.append("""

                INSTRUCTIUNI:
                - Raspunde in romana, in 1-4 propozitii complete, folosind doar cifrele din datele de mai sus.
                - Nu copia listele de date; foloseste-le doar ca sa formulezi raspunsul.
                - Pentru totaluri foloseste randurile care incep cu TOTAL; pentru bugete, randul "Rezumat bugete".
                - Daca ti se cer sfaturi de economisire, porneste de la categoriile pe care se cheltuie cel mai mult.
                - %s
                """.formatted(NO_ADVICE_RULE));
        return sb.toString();
    }

    /** Comparatia pe categorii e calculata in Java, ca modelul sa nu trebuiasca sa faca aritmetica. */
    private static String compareCategories(MonthlyReport current, MonthlyReport previous) {
        Map<String, java.math.BigDecimal> before = new java.util.HashMap<>();
        previous.expensesByCategory().forEach(c -> before.put(c.categoryName(), c.total()));
        StringBuilder sb = new StringBuilder();
        for (CategoryShare c : current.expensesByCategory()) {
            java.math.BigDecimal prev = before.remove(c.categoryName());
            sb.append("- ").append(c.categoryName()).append(": ").append(c.total());
            if (prev == null) {
                sb.append(" (luna anterioara: 0)");
            } else {
                double change = com.financialassistant.common.Money.percent(c.total().subtract(prev), prev);
                sb.append(" (luna anterioara: ").append(prev).append(", ").append(change > 0 ? "+" : "").append(change).append("%)");
            }
            sb.append('\n');
        }
        before.forEach((name, prev) -> sb.append("- ").append(name).append(": nimic luna aceasta (luna anterioara: ").append(prev).append(") - NU da sfaturi pentru ea\n"));
        return sb.toString();
    }

    private static String describe(MonthlyReport r) {
        StringBuilder sb = new StringBuilder();
        sb.append("Perioada: ").append(String.format("%02d/%d", r.month(), r.year())).append('\n')
                .append("TOTAL venituri: ").append(r.totalIncome()).append(' ').append(r.currency()).append('\n')
                .append("TOTAL cheltuieli (toate categoriile adunate): ").append(r.totalExpense()).append(' ').append(r.currency()).append('\n')
                .append("Economisit (net): ").append(r.net()).append(" (rata de economisire ").append(r.savingsRate()).append("%)\n");
        if (r.expenseChangePercent() != null) {
            sb.append("Schimbare cheltuieli fata de luna anterioara: ").append(r.expenseChangePercent()).append("%\n");
        }
        r.expensesByCategory().stream().max(java.util.Comparator.comparing(CategoryShare::total)).ifPresent(top ->
                sb.append("Categoria pe care s-a cheltuit CEL MAI MULT: ").append(top.categoryName()).append(" (")
                        .append(top.total()).append(' ').append(r.currency()).append(", ").append(top.percent())
                        .append("% din total)\n"));
        sb.append("Detaliu: cheltuieli pe fiecare categorie (fiecare e doar o parte din total):\n");
        for (CategoryShare c : r.expensesByCategory()) {
            sb.append("- ").append(c.categoryName()).append(": ").append(c.total()).append(" (").append(c.percent())
                    .append("%, ").append(c.count()).append(" tranzactii)\n");
        }
        return sb.toString();
    }
}
