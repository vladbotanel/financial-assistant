package com.financialassistant.ai;

import com.financialassistant.ai.CategorizationService.CategorySuggestion;
import com.financialassistant.ai.OllamaClient.ChatResult;
import com.financialassistant.category.Category;
import com.financialassistant.category.CategoryRepository;
import com.financialassistant.common.BusinessException;
import com.financialassistant.transaction.Transaction;
import com.financialassistant.transaction.TransactionRepository;
import com.financialassistant.transaction.TransactionType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CategorizationServiceTest {
    private final OllamaClient ollama = mock(OllamaClient.class);
    private final CategoryRepository categories = mock(CategoryRepository.class);
    private final TransactionRepository transactions = mock(TransactionRepository.class);
    private final CategorizationService service = new CategorizationService(ollama, categories, transactions);

    private static Category category(long id, String name) {
        Category c = new Category(name, TransactionType.EXPENSE, "#000000", null);
        c.setId(id);
        return c;
    }

    @BeforeEach
    void setUp() {
        when(categories.findByUserIdAndTypeOrderByName(1L, TransactionType.EXPENSE)).thenReturn(List.of(
                category(1, "Mancare"), category(2, "Restaurante"), category(3, "Transport"), category(4, "Divertisment"),
                category(5, "Locuinta"), category(6, "Shopping"), category(7, "Facturi")));
    }

    @Test
    void usesAiAnswerWhenItMatchesACategory() {
        when(ollama.chat(anyList(), anyDouble())).thenReturn(new ChatResult("Transport", 50, 2));
        CategorySuggestion s = service.suggest(1L, "cursa aeroport", new BigDecimal("80"), TransactionType.EXPENSE);
        assertEquals(3L, s.categoryId());
        assertEquals(CategorizationService.SOURCE_AI, s.source());
    }

    @Test
    void fallsBackToKeywordsWhenAiIsDown() {
        when(ollama.chat(anyList(), anyDouble()))
                .thenThrow(new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "Ollama oprit"));
        CategorySuggestion s = service.suggest(1L, "LIDL Cluj", new BigDecimal("87"), TransactionType.EXPENSE);
        assertEquals(1L, s.categoryId());
        assertEquals(CategorizationService.SOURCE_RULES, s.source());
    }

    @Test
    void knownMerchantsUseRulesWithoutCallingAi() {
        CategorySuggestion s = service.suggest(1L, "Netflix abonament", new BigDecimal("55"), TransactionType.EXPENSE);
        assertEquals(4L, s.categoryId());
        assertEquals(CategorizationService.SOURCE_RULES, s.source());
        verifyNoInteractions(ollama);
    }

    @Test
    void returnsNoneWhenAiAnswersNonsense() {
        when(ollama.chat(anyList(), anyDouble())).thenReturn(new ChatResult("Nu stiu sigur", 50, 4));
        CategorySuggestion s = service.suggest(1L, "ceva ciudat", new BigDecimal("10"), TransactionType.EXPENSE);
        assertNull(s.categoryId());
        assertEquals(CategorizationService.SOURCE_NONE, s.source());
    }

    @Test
    void keywordsMatchWholeWordsOnly() {
        assertTrue(CategorizationService.containsWord("bolt cursa centru", "bolt"));
        assertFalse(CategorizationService.containsWord("bolt cursa centru", "curs"));
        assertTrue(CategorizationService.containsWord("mcdonald's meniu", "mcdonald"));
    }

    @Test
    void normalizeRemovesDiacritics() {
        assertEquals("mancare sanatoasa", CategorizationService.normalize("  Mâncare Sănătoasă "));
    }
    @Test
    void furnitureAndRenovationGoToHousingNotShopping() {
        for (String d : List.of("Am cumparat un pat", "vopsea lavabila", "Saltele Dormeo", "canapea noua", "bec si prize")) {
            CategorySuggestion s = service.suggest(1L, d, new BigDecimal("500"), TransactionType.EXPENSE);
            assertEquals(5L, s.categoryId(), d);
            assertEquals(CategorizationService.SOURCE_RULES, s.source(), d);
        }
        assertEquals(6L, service.suggest(1L, "tricou nou", BigDecimal.TEN, TransactionType.EXPENSE).categoryId());
        verifyNoInteractions(ollama);
    }

    @Test
    void moreSpecificKeywordWins() {
        assertEquals(7L, service.suggest(1L, "abonament telefon Orange", BigDecimal.TEN, TransactionType.EXPENSE).categoryId());
        assertEquals(6L, service.suggest(1L, "telefon nou", BigDecimal.TEN, TransactionType.EXPENSE).categoryId());
    }

    @Test
    void learnsFromCategoriesChosenByTheUser() {
        Transaction past = new Transaction();
        past.setDescription("Masa de calcat Kaufland");
        past.setCategory(category(5, "Locuinta"));
        when(transactions.confirmedCategorizations(eq(1L), eq(TransactionType.EXPENSE), any())).thenReturn(List.of(past));

        CategorySuggestion s = service.suggest(1L, "masa de calcat", new BigDecimal("120"), TransactionType.EXPENSE);
        assertEquals(5L, s.categoryId());
        assertEquals(CategorizationService.SOURCE_HISTORY, s.source());
        verifyNoInteractions(ollama);
    }

    @Test
    void stemsMatchInflectedForms() {
        assertTrue(CategorizationService.containsWord("vopsele si pensule", "vops*"));
        assertFalse(CategorizationService.containsWord("ovopsea", "vops*"));
        assertTrue(CategorizationService.sameWord("saltea", "saltele"));
        assertFalse(CategorizationService.sameWord("curs", "cursa"));
    }
}
