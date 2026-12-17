package com.financialassistant.goal;

import com.financialassistant.common.Money;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

public final class GoalDtos {
    private GoalDtos() {
    }

    public record GoalRequest(
            @NotNull Long userId,
            @NotBlank @Size(max = 255, message = "maxim 255 de caractere") String name,
            @NotNull @DecimalMin(value = "0.01", message = "tinta trebuie sa fie pozitiva") @DecimalMax(value = Money.MAX_AMOUNT, message = "suma este prea mare") BigDecimal targetAmount,
            LocalDate deadline) {
    }

    public record ContributionRequest(
            @NotNull Long accountId,
            @NotNull @DecimalMin(value = "0.01", message = "suma trebuie sa fie pozitiva") @DecimalMax(value = Money.MAX_AMOUNT, message = "suma este prea mare") BigDecimal amount,
            LocalDate date,
            @Size(max = 255, message = "maxim 255 de caractere") String note) {
    }

    /**
     * Pe langa datele obiectivului, calculeaza progresul: procent, cat mai e, cate luni au ramas
     * pana la termen si cat ar trebui pus deoparte lunar ca sa fie atins la timp.
     */
    public record GoalResponse(Long id, Long userId, String name, BigDecimal targetAmount, BigDecimal currentAmount,
                               BigDecimal remainingAmount, double percentComplete, LocalDate deadline,
                               Long monthsLeft, BigDecimal monthlyNeeded, GoalStatus status, LocalDateTime createdAt) {
        public static GoalResponse from(SavingsGoal g) {
            BigDecimal remaining = g.getTargetAmount().subtract(g.getCurrentAmount()).max(BigDecimal.ZERO);
            Long monthsLeft = null;
            BigDecimal monthly = null;
            if (g.getDeadline() != null && g.getStatus() == GoalStatus.ACTIVE) {
                long days = ChronoUnit.DAYS.between(LocalDate.now(), g.getDeadline());
                monthsLeft = Math.max(0, (long) Math.ceil(days / 30.0));
                monthly = remaining.divide(BigDecimal.valueOf(Math.max(1, monthsLeft)), 2, RoundingMode.HALF_UP);
            }
            return new GoalResponse(g.getId(), g.getUser().getId(), g.getName(), g.getTargetAmount(),
                    g.getCurrentAmount(), Money.of(remaining),
                    Math.min(100.0, Money.percent(g.getCurrentAmount(), g.getTargetAmount())),
                    g.getDeadline(), monthsLeft, monthly, g.getStatus(), g.getCreatedAt());
        }
    }

    public record ContributionResponse(Long id, Long goalId, Long accountId, String accountName, BigDecimal amount,
                                       LocalDate date, String note) {
        public static ContributionResponse from(GoalContribution c) {
            return new ContributionResponse(c.getId(), c.getGoal().getId(), c.getAccount().getId(),
                    c.getAccount().getName(), c.getAmount(), c.getDate(), c.getNote());
        }
    }
}
