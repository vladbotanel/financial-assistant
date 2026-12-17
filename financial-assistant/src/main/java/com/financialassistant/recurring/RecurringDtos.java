package com.financialassistant.recurring;

import com.financialassistant.transaction.TransactionDtos.TransactionResponse;
import com.financialassistant.common.Money;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class RecurringDtos {
    private RecurringDtos() {
    }

    public record RecurringPaymentRequest(
            @NotNull Long userId,
            @NotNull Long accountId,
            @NotNull Long categoryId,
            @NotBlank @Size(max = 255, message = "maxim 255 de caractere") String name,
            @NotNull @DecimalMin(value = "0.01", message = "suma trebuie sa fie pozitiva") @DecimalMax(value = Money.MAX_AMOUNT, message = "suma este prea mare") BigDecimal amount,
            @NotNull Frequency frequency,
            @NotNull LocalDate nextDueDate,
            Boolean active) {
    }

    public record RecurringPaymentResponse(Long id, Long userId, Long accountId, String accountName, Long categoryId,
                                           String categoryName, String name, BigDecimal amount, Frequency frequency,
                                           LocalDate nextDueDate, boolean active) {
        public static RecurringPaymentResponse from(RecurringPayment r) {
            return new RecurringPaymentResponse(r.getId(), r.getUser().getId(), r.getAccount().getId(),
                    r.getAccount().getName(), r.getCategory().getId(), r.getCategory().getName(), r.getName(),
                    r.getAmount(), r.getFrequency(), r.getNextDueDate(), r.isActive());
        }
    }

    public record ProcessResult(LocalDate processedUntil, int processed, int failed, int remindersSent,
                                List<TransactionResponse> createdTransactions) {
    }
}
