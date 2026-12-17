package com.financialassistant.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import com.financialassistant.common.Money;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class AccountDtos {
    private AccountDtos() {
    }

    /** La creare se poate da un sold initial; la editare soldul NU se schimba (doar prin tranzactii). */
    public record AccountRequest(
            @NotNull Long userId,
            @NotBlank @Size(max = 255, message = "maxim 255 de caractere") String name,
            @NotNull AccountType type,
            @Pattern(regexp = "[A-Z]{3}", message = "moneda trebuie sa fie un cod de 3 litere") String currency,
            @DecimalMax(value = Money.MAX_AMOUNT, message = "suma este prea mare")
            @DecimalMin(value = "-" + Money.MAX_AMOUNT, message = "suma este prea mare") BigDecimal initialBalance) {
    }

    public record AccountResponse(Long id, Long userId, String name, AccountType type, BigDecimal balance,
                                  String currency, LocalDateTime createdAt) {
        public static AccountResponse from(Account a) {
            return new AccountResponse(a.getId(), a.getUser().getId(), a.getName(), a.getType(), a.getBalance(),
                    a.getCurrency(), a.getCreatedAt());
        }
    }
}
