package com.financialassistant.transaction;

import com.financialassistant.common.Money;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class TransactionDtos {
    private TransactionDtos() {
    }

    /**
     * Daca categoryId lipseste si autoCategorize = true, categoria e aleasa de AI pe baza descrierii.
     * Daca date lipseste, se foloseste ziua curenta.
     */
    public record TransactionRequest(
            @NotNull Long accountId,
            Long categoryId,
            @NotNull TransactionType type,
            @NotNull @DecimalMin(value = "0.01", message = "suma trebuie sa fie pozitiva") @DecimalMax(value = Money.MAX_AMOUNT, message = "suma este prea mare") BigDecimal amount,
            @Size(max = 255, message = "maxim 255 de caractere") String description,
            LocalDate date,
            Boolean autoCategorize) {
    }

    /** Filtrele pentru cautare - toate optionale in afara de userId. */
    public record TransactionFilter(Long userId, Long accountId, Long categoryId, TransactionType type,
                                    LocalDate from, LocalDate to, BigDecimal minAmount, BigDecimal maxAmount,
                                    String q, Boolean uncategorized) {
    }

    public record TransactionResponse(Long id, BigDecimal amount, TransactionType type, String description,
                                      LocalDate date, Long accountId, String accountName, Long categoryId,
                                      String categoryName, String categoryColor, boolean aiCategorized,
                                      Long recurringPaymentId, LocalDateTime createdAt) {
        public static TransactionResponse from(Transaction t) {
            return new TransactionResponse(t.getId(), t.getAmount(), t.getType(), t.getDescription(), t.getDate(),
                    t.getAccount().getId(), t.getAccount().getName(),
                    t.getCategory() == null ? null : t.getCategory().getId(),
                    t.getCategory() == null ? null : t.getCategory().getName(),
                    t.getCategory() == null ? null : t.getCategory().getColor(),
                    t.isAiCategorized(),
                    t.getRecurringPayment() == null ? null : t.getRecurringPayment().getId(),
                    t.getCreatedAt());
        }
    }
}
