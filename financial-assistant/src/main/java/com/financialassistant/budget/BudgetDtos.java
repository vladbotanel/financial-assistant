package com.financialassistant.budget;

import com.financialassistant.common.Money;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public final class BudgetDtos {
    private BudgetDtos() {
    }

    public record BudgetRequest(
            @NotNull Long userId,
            @NotNull Long categoryId,
            @NotNull @DecimalMin(value = "0.01", message = "limita trebuie sa fie pozitiva") @DecimalMax(value = Money.MAX_AMOUNT, message = "suma este prea mare") BigDecimal limitAmount,
            @NotNull @Min(2000) @Max(2100) Integer year,
            @NotNull @Min(1) @Max(12) Integer month) {
    }

    public record BudgetResponse(Long id, Long userId, Long categoryId, String categoryName, BigDecimal limitAmount,
                                 int year, int month) {
        public static BudgetResponse from(Budget b) {
            return new BudgetResponse(b.getId(), b.getUser().getId(), b.getCategory().getId(),
                    b.getCategory().getName(), b.getLimitAmount(), b.getYear(), b.getMonth());
        }
    }

    public enum BudgetState {OK, WARNING, EXCEEDED}

    /** Situatia unui buget: cat s-a cheltuit, cat a ramas, procent. */
    public record BudgetStatus(Long budgetId, Long categoryId, String categoryName, String categoryColor,
                               BigDecimal limitAmount, BigDecimal spent, BigDecimal remaining, double percentUsed,
                               BudgetState state) {
    }

    public record CopyBudgetsRequest(@NotNull Long userId,
                                     @NotNull @Min(2000) @Max(2100) Integer fromYear, @NotNull @Min(1) @Max(12) Integer fromMonth,
                                     @NotNull @Min(2000) @Max(2100) Integer toYear, @NotNull @Min(1) @Max(12) Integer toMonth) {
    }
}
