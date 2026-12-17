package com.financialassistant.ai;

import com.financialassistant.ai.OllamaClient.Message;
import com.financialassistant.category.Category;
import com.financialassistant.category.CategoryRepository;
import com.financialassistant.common.BusinessException;
import com.financialassistant.transaction.Transaction;
import com.financialassistant.transaction.TransactionRepository;
import com.financialassistant.transaction.TransactionType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Alege automat categoria unei tranzactii pe baza descrierii (ex: "Lidl 87 lei" -> Mancare). Abordare hibrida,
 * in 3 pasi, de la cel mai sigur la cel mai "creativ":
 * 1. ISTORIC - daca utilizatorul a mai pus o tranzactie asemanatoare intr-o categorie aleasa de el
 *    ("pat IKEA" -> Locuinta), o refolosim. Asa aplicatia "invata" din corecturile lui.
 * 2. DICTIONAR - cuvinte cheie (comercianti si obiecte uzuale: Lidl, Bolt, pat, vopsea, tricou...), cu radacini
 *    de cuvant ca sa prinda si formele flexionate (vopsea / vopsele / vopsit).
 * 3. MODEL AI - pentru restul ("Bilet avion Wizz Air", "Cina aniversare") intrebam modelul local, dandu-i
 *    categoriile utilizatorului impreuna cu ce inseamna fiecare si cateva exemple.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CategorizationService {
    public static final String SOURCE_AI = "AI";
    public static final String SOURCE_RULES = "RULES";
    public static final String SOURCE_HISTORY = "HISTORY";
    public static final String SOURCE_NONE = "NONE";

    /** Cate tranzactii anterioare ale utilizatorului analizam pentru pasul "istoric". */
    private static final int HISTORY_SIZE = 300;

    public record CategorySuggestion(Long categoryId, String categoryName, String source, String aiAnswer) {
    }

    /**
     * Categorie implicita -> cuvinte cheie (fara diacritice, litere mici). Un cuvant terminat in "*" este o radacina:
     * "vops*" prinde "vopsea", "vopsele", "vopsit". Restul se potrivesc doar ca si cuvinte intregi.
     */
    private static final Map<String, List<String>> KEYWORDS = Map.ofEntries(
            Map.entry("mancare", List.of("lidl", "kaufland", "mega image", "carrefour", "profi", "penny", "auchan",
                    "cora", "selgros", "metro", "la doi pasi", "supermarket", "hypermarket", "minimarket", "magazin alimentar",
                    "alimentar*", "piata", "paine", "brutari*", "macelari*", "lapte", "oua", "carne", "legume", "fructe",
                    "branza", "mezeluri", "cumparaturi alimentare", "dulciuri", "ciocolata", "suc", "sucuri", "vin", "hrana pentru animale", "hrana pisica", "hrana caine")),
            Map.entry("restaurante", List.of("glovo", "tazz", "bolt food", "foodpanda", "restaurant*", "pizz*", "mcdonald*",
                    "kfc", "burger*", "cafe", "cafea", "cafenea", "starbucks", "shaorma", "kebab", "bere", "bar", "pub",
                    "bistro", "cina", "pranz", "terasa", "sushi", "cofetari*", "prajitur*", "inghetata")),
            Map.entry("transport", List.of("uber", "bolt", "taxi", "benzin*", "motorin*", "carburant", "omv", "petrom",
                    "mol", "rompetrol", "lukoil", "stb", "ctp", "tren", "cfr", "autobuz", "tramvai", "troleibuz", "metrou",
                    "parcare", "avion", "zbor", "wizz", "tarom", "ryanair", "flixbus", "autocar", "rovinieta", "itp",
                    "service auto", "vulcanizare", "anvelop*", "rca", "casco", "spalatorie auto", "trotinet*",
                    "abonament transport")),
            Map.entry("locuinta", List.of("chirie", "intretinere", "asociatia de proprietari", "ikea", "dedeman",
                    "leroy merlin", "hornbach", "brico*", "jysk", "mobexpert", "kika", "mobila", "mobilier", "pat", "paturi",
                    "saltea", "saltele", "canapea", "canapele", "fotoliu", "fotolii", "dulap*", "comoda", "noptier*",
                    "scaun*", "masuta", "birou", "raft*", "etajer*", "vopsea", "vopsele", "vopsit*", "lavabil*", "glet",
                    "amorsa", "pensul*", "trafalet", "zugrav*", "renov*", "faianta", "gresie", "parchet", "laminat", "tapet",
                    "ciment", "rigips", "adeziv", "silicon", "instalator*", "instalati*", "electrician", "robinet*", "bec",
                    "becuri", "priz*", "intrerupator*", "lustra", "lustre", "veioza", "perdea", "perdele", "draperi*",
                    "jaluzel*", "covor", "covoare", "lenjerie de pat", "perna", "perne", "plapum*", "pilota", "prosop*",
                    "vesela", "tacamuri", "oale", "tigai*", "detergent*", "burete", "bureti", "curatenie", "mop",
                    "aspirator", "electrocasnic*", "frigider", "masina de spalat", "cuptor", "plante", "ghiveci*", "gradin*",
                    "scule", "bormasina", "surub*", "cuie", "yala", "usa", "usi", "termopan", "centrala", "calorifer*",
                    "aer conditionat", "chiuveta", "cada", "pentru casa", "decorati*", "oglind*",
                    "cuier", "rama foto", "patur*", "fierbator", "espressor", "depozitare", "cutie depozitare", "masa de calcat", "fier de calcat")),
            Map.entry("facturi", List.of("factura", "facturi", "enel", "engie", "electrica", "eon", "digi", "rcs", "rds",
                    "orange", "vodafone", "telekom", "internet", "curent", "energie electrica", "gaz", "gaze", "apa",
                    "apa nova", "abonament telefon", "abonament mobil", "cablu tv", "salubritate", "gunoi")),
            Map.entry("divertisment", List.of("netflix", "spotify", "hbo", "disney", "cinema*", "film", "filme", "steam",
                    "playstation", "xbox", "nintendo", "jocuri", "joc video", "concert*", "festival*", "untold",
                    "electric castle", "youtube", "teatru", "opera", "club", "bowling", "biliard", "escape room", "karaoke",
                    "vacanta", "excursie", "hotel", "cazare", "booking", "airbnb")),
            Map.entry("sanatate", List.of("farmaci*", "catena", "dona", "help net", "sensiblu", "medic", "medicul",
                    "medicament*", "stomatolog*", "dentist", "clinica", "regina maria", "medlife", "sanador", "spital",
                    "analize", "consultatie", "vitamine", "ochelari", "lentile", "sala", "fitness", "world class",
                    "kinetoterapie", "psiholog*", "paracetamol", "nurofen", "parasinus")),
            Map.entry("shopping", List.of("emag", "zara", "h&m", "altex", "flanco", "media galaxy", "decathlon", "about you",
                    "fashion days", "answear", "reserved", "bershka", "nike", "adidas", "haine", "pantofi", "adidasi",
                    "incaltaminte", "imbracaminte", "tricou*", "bluz*", "camas*", "pantalon*", "blug*", "rochi*", "geac*",
                    "palton", "fusta", "sosete", "ceas", "bijuteri*", "parfum*", "cosmetic*", "machiaj", "sephora",
                    "notino", "frizer*", "coafor", "barber*", "sampon", "gel de dus", "jucari*", "telefon nou", "iphone", "laptop", "tableta", "casti", "televizor", "smartwatch")),
            Map.entry("educatie", List.of("carte", "carti", "carturesti", "librari*", "curs", "cursuri", "udemy", "coursera",
                    "taxa", "taxa de scolarizare", "facultate", "universitate", "scoala", "meditati*", "rechizite",
                    "manuale", "caiet*", "pixuri", "examen", "licenta")),
            Map.entry("salariu", List.of("salariu", "salary", "leafa", "avans salariu", "bonus", "prima")),
            Map.entry("bursa", List.of("bursa", "bursa de merit", "bursa sociala")),
            Map.entry("cadouri", List.of("cadou", "ziua", "craciun", "paste", "aniversare")),
            Map.entry("alte venituri", List.of("dobanda", "vanzare", "vandut", "olx", "rambursare", "refund", "freelance"))
    );

    /** Ce inseamna fiecare categorie implicita - ii explicam modelului AI ca sa nu le confunde (ex: pat != Shopping). */
    private static final Map<String, String> DESCRIPTIONS = Map.ofEntries(
            Map.entry("mancare", "alimente, dulciuri, bauturi cumparate de la magazin sau piata"),
            Map.entry("restaurante", "restaurante, fast-food, cafenele, baruri, livrare de mancare"),
            Map.entry("transport", "combustibil, taxi, transport public, tren, avion, masina"),
            Map.entry("locuinta", "chirie, mobila, renovare, electrocasnice, decoratiuni, curatenie, orice obiect pentru casa"),
            Map.entry("facturi", "curent, gaz, apa, internet, abonament de telefon"),
            Map.entry("divertisment", "filme, streaming, jocuri, concerte, iesiri, vacante"),
            Map.entry("sanatate", "medicamente, medic, dentist, analize, sport"),
            Map.entry("shopping", "haine, incaltaminte, cosmetice, ingrijire personala, electronice, jucarii"),
            Map.entry("educatie", "carti, cursuri, taxe scolare, rechizite"),
            Map.entry("altele", "orice altceva"),
            Map.entry("salariu", "salariul lunar, bonusuri de la angajator"),
            Map.entry("bursa", "bursa de studiu"),
            Map.entry("cadouri", "bani primiti cadou"),
            Map.entry("alte venituri", "vanzari, dobanzi, rambursari, alte incasari")
    );

    /** Exemple pentru model (doar cele ale caror categorii exista la utilizator sunt trimise). */
    private static final Map<String, String> EXAMPLES = new LinkedHashMap<>();

    static {
        EXAMPLES.put("am cumparat un pat dublu", "Locuinta");
        EXAMPLES.put("oglinda pentru hol", "Locuinta");
        EXAMPLES.put("tricou si blugi", "Shopping");
        EXAMPLES.put("ciocolata", "Mancare");
        EXAMPLES.put("pizza cu colegii", "Restaurante");
        EXAMPLES.put("bilet avion", "Transport");
        EXAMPLES.put("paracetamol", "Sanatate");
        EXAMPLES.put("factura curent", "Facturi");
        EXAMPLES.put("bilet concert", "Divertisment");
        EXAMPLES.put("curs online de engleza", "Educatie");
    }

    /** Cuvinte care nu spun nimic despre categorie - ignorate la comparatia cu istoricul. */
    private static final Set<String> STOPWORDS = Set.of("am", "un", "o", "de", "la", "si", "pentru", "cu", "din", "in",
            "pe", "nou", "noua", "noi", "cumparat", "cumparata", "cumparate", "cumparaturi", "plata", "platit", "lei", "ron",
            "euro", "eur", "bani", "luna", "lunar", "lunara", "ceva", "niste", "alt", "alta", "the", "and", "for", "buc",
            "bucati", "mea", "meu", "mele", "mei");

    private static final Map<String, List<Pattern>> PATTERNS = KEYWORDS.entrySet().stream().collect(Collectors.toMap(
            Map.Entry::getKey, e -> e.getValue().stream().map(CategorizationService::keywordPattern).toList()));

    private final OllamaClient ollama;
    private final CategoryRepository categories;
    private final TransactionRepository transactions;

    public CategorySuggestion suggest(Long userId, String description, BigDecimal amount, TransactionType type) {
        List<Category> options = categories.findByUserIdAndTypeOrderByName(userId, type);
        if (options.isEmpty() || description == null || description.isBlank()) {
            return new CategorySuggestion(null, null, SOURCE_NONE, null);
        }

        Optional<Category> byHistory = matchByHistory(userId, type, description, options);
        if (byHistory.isPresent()) {
            return new CategorySuggestion(byHistory.get().getId(), byHistory.get().getName(), SOURCE_HISTORY, null);
        }

        Optional<Category> byRules = matchByKeywords(description, options);
        if (byRules.isPresent()) {
            return new CategorySuggestion(byRules.get().getId(), byRules.get().getName(), SOURCE_RULES, null);
        }

        String aiAnswer = null;
        try {
            aiAnswer = askModel(description, type, options);
            Optional<Category> match = matchByName(aiAnswer, options);
            if (match.isPresent()) {
                return new CategorySuggestion(match.get().getId(), match.get().getName(), SOURCE_AI, aiAnswer);
            }
        } catch (BusinessException e) {
            log.warn("AI indisponibil pentru categorizare: {}", e.getMessage());
        }
        return new CategorySuggestion(null, null, SOURCE_NONE, aiAnswer);
    }

    // ---------------------------------------------------------------- 1. istoric

    /**
     * Cautam cea mai recenta tranzactie categorisita de utilizator (nu de AI) care contine toate cuvintele
     * semnificative din descrierea noua. Ex: daca "Saltea Dormeo" a fost pusa manual la Locuinta,
     * atunci si "saltea" va merge la Locuinta.
     */
    Optional<Category> matchByHistory(Long userId, TransactionType type, String description, List<Category> options) {
        List<String> wanted = significantWords(description);
        if (wanted.isEmpty()) return Optional.empty();
        Map<Long, Category> allowed = options.stream().collect(Collectors.toMap(Category::getId, c -> c));

        for (Transaction past : transactions.confirmedCategorizations(userId, type, Limit.of(HISTORY_SIZE))) {
            Category category = allowed.get(past.getCategory().getId());
            if (category == null) continue;
            List<String> pastWords = significantWords(past.getDescription());
            if (wanted.stream().allMatch(w -> pastWords.stream().anyMatch(p -> sameWord(w, p)))) {
                return Optional.of(category);
            }
        }
        return Optional.empty();
    }

    static List<String> significantWords(String text) {
        if (text == null) return List.of();
        return Arrays.stream(normalize(text).split("[^a-z0-9]+"))
                .filter(w -> w.length() >= 3 && !STOPWORDS.contains(w) && !w.chars().allMatch(Character::isDigit))
                .distinct()
                .toList();
    }

    /** Acelasi cuvant sau aceeasi radacina de minim 5 litere ("saltea" ~ "saltele", dar "curs" !~ "cursa"). */
    static boolean sameWord(String a, String b) {
        if (a.equals(b)) return true;
        return a.length() >= 5 && b.length() >= 5 && a.regionMatches(0, b, 0, 5);
    }

    // ---------------------------------------------------------------- 2. dictionar

    /**
     * Fiecare categorie primeste un scor = suma lungimilor cuvintelor cheie gasite, ca expresia mai specifica
     * sa castige ("abonament telefon" -> Facturi, chiar daca "telefon nou" ar fi Shopping).
     */
    static Optional<Category> matchByKeywords(String description, List<Category> options) {
        String text = normalize(description);
        Category best = null;
        int bestScore = 0;
        for (Category c : options) {
            List<String> words = KEYWORDS.get(normalize(c.getName()));
            if (words == null) continue;
            List<Pattern> patterns = PATTERNS.get(normalize(c.getName()));
            int score = 0;
            for (int i = 0; i < words.size(); i++) {
                if (patterns.get(i).matcher(text).find()) score += words.get(i).length();
            }
            if (score > bestScore) {
                bestScore = score;
                best = c;
            }
        }
        return Optional.ofNullable(best);
    }

    /** Potrivire pe cuvinte intregi: "curs" NU se potriveste in "cursa". Cu "*" la final: radacina ("vops*"). */
    static boolean containsWord(String text, String keyword) {
        return keywordPattern(keyword).matcher(text).find();
    }

    private static Pattern keywordPattern(String keyword) {
        boolean stem = keyword.endsWith("*");
        String word = stem ? keyword.substring(0, keyword.length() - 1) : keyword;
        return Pattern.compile("(^|[^a-z0-9])" + Pattern.quote(word) + (stem ? "[a-z]*" : "") + "([^a-z0-9]|$)");
    }

    // ---------------------------------------------------------------- 3. model AI

    /**
     * Modelul local e mic (1B parametri), asa ca il ajutam cat putem:
     * - fiecare categorie vine cu o scurta explicatie ("Locuinta = mobila, renovare...");
     * - exemplele sunt date ca mini-conversatie (intrebare -> raspuns), nu ca text - modelele mici le imita mult mai bine;
     * - intrebarea il pune sa se gandeasca la CE s-a platit, nu doar ca a fost o cumparatura.
     * Testat pe 18 descrieri necunoscute: 13 corecte, fata de 8 cu exemplele scrise in instructiuni.
     */
    private String askModel(String description, TransactionType type, List<Category> options) {
        Set<String> available = options.stream().map(c -> normalize(c.getName())).collect(Collectors.toSet());
        String list = options.stream()
                .map(c -> {
                    String hint = DESCRIPTIONS.get(normalize(c.getName()));
                    return c.getName() + (hint == null ? "" : " = " + hint);
                })
                .collect(Collectors.joining("\n"));
        String kind = type == TransactionType.INCOME ? "venituri" : "cheltuieli";

        List<Message> messages = new ArrayList<>();
        messages.add(Message.system("Clasifici " + kind + " in categorii. Categorii posibile:\n" + list
                + "\nRaspunzi cu un singur cuvant: numele categoriei."));
        if (type == TransactionType.EXPENSE) {
            EXAMPLES.forEach((example, category) -> {
                if (!available.contains(normalize(category))) return;
                messages.add(Message.user(question(example)));
                messages.add(new Message("assistant", category));
            });
        }
        messages.add(Message.user(question(description)));
        return ollama.chat(messages, 0.0).content();
    }

    private static String question(String description) {
        return "Tranzactie: \"" + description + "\". Ce obiect sau serviciu s-a platit si in ce categorie intra? "
                + "Raspunde doar cu categoria.";
    }

    /** Cautam in raspunsul modelului numele unei categorii (cel mai lung care apare, ca sa evitam potriviri partiale). */
    static Optional<Category> matchByName(String answer, List<Category> options) {
        if (answer == null) return Optional.empty();
        String normalized = normalize(answer);
        List<Category> found = new ArrayList<>(options.stream()
                .filter(c -> containsWord(normalized, normalize(c.getName())))
                .toList());
        if (found.isEmpty()) {
            found.addAll(options.stream().filter(c -> normalized.contains(normalize(c.getName()))).toList());
        }
        return found.stream().max(Comparator.comparingInt(c -> c.getName().length()));
    }

    /** "Mâncare" -> "mancare" (fara diacritice, litere mici). */
    static String normalize(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase().trim();
    }
}
