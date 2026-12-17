package com.financialassistant.ai;

import com.financialassistant.ai.AiService.ChatMessage;
import com.financialassistant.ai.AiService.ChatResponse;
import com.financialassistant.ai.AiService.InsightsResponse;
import com.financialassistant.ai.CategorizationService.CategorySuggestion;
import com.financialassistant.transaction.TransactionType;
import com.financialassistant.user.UserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {
    private final AiService aiService;
    private final CategorizationService categorizer;
    private final UserService userService;

    public record CategorizeRequest(@NotNull Long userId, @NotBlank String description, BigDecimal amount,
                                    TransactionType type) {
    }

    public record ChatRequest(@NotNull Long userId, @NotBlank String message, List<ChatMessage> history) {
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return aiService.status();
    }

    /** Sugereaza categoria pentru o descriere (frontend-ul o poate apela in timp ce utilizatorul scrie). */
    @PostMapping("/categorize")
    public CategorySuggestion categorize(@Valid @RequestBody CategorizeRequest request) {
        userService.getEntity(request.userId()); // 404 pentru un utilizator inexistent
        return categorizer.suggest(request.userId(), request.description(), request.amount(),
                request.type() == null ? TransactionType.EXPENSE : request.type());
    }

    @GetMapping("/insights")
    public InsightsResponse insights(@RequestParam Long userId,
                                     @RequestParam(required = false) Integer year,
                                     @RequestParam(required = false) Integer month) {
        YearMonth now = YearMonth.now();
        return aiService.insights(userId, year == null ? now.getYear() : year, month == null ? now.getMonthValue() : month);
    }

    @PostMapping("/chat")
    public ChatResponse chat(@Valid @RequestBody ChatRequest request) {
        return aiService.chat(request.userId(), request.message(), request.history());
    }
}
