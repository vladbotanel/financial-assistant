package com.financialassistant.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {
    private Money() {
    }

    /** Cea mai mare suma care incape in coloanele DECIMAL(15,2) din baza de date. */
    public static final String MAX_AMOUNT = "9999999999999.99";

    public static BigDecimal of(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(2) : value.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    /** part / total * 100, rotunjit la o zecimala; 0 daca total e 0. */
    public static double percent(BigDecimal part, BigDecimal total) {
        if (total == null || total.signum() == 0) return 0;
        return nz(part).multiply(BigDecimal.valueOf(100)).divide(total, 1, RoundingMode.HALF_UP).doubleValue();
    }
}
