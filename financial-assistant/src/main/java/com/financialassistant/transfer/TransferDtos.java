package com.financialassistant.transfer;

import com.financialassistant.common.Money;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class TransferDtos {
    private TransferDtos() {
    }

    public record TransferRequest(
            @NotNull Long fromAccountId,
            @NotNull Long toAccountId,
            @NotNull @DecimalMin(value = "0.01", message = "suma trebuie sa fie pozitiva") @DecimalMax(value = Money.MAX_AMOUNT, message = "suma este prea mare") BigDecimal amount,
            @Size(max = 255, message = "maxim 255 de caractere") String description,
            LocalDate date) {
    }

    public record TransferResponse(Long id, Long fromAccountId, String fromAccountName, Long toAccountId,
                                   String toAccountName, BigDecimal amount, String description, LocalDate date,
                                   LocalDateTime createdAt) {
        public static TransferResponse from(Transfer t) {
            return new TransferResponse(t.getId(), t.getFromAccount().getId(), t.getFromAccount().getName(),
                    t.getToAccount().getId(), t.getToAccount().getName(), t.getAmount(), t.getDescription(),
                    t.getDate(), t.getCreatedAt());
        }
    }
}
