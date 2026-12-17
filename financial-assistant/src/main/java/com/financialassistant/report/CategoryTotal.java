package com.financialassistant.report;

import java.math.BigDecimal;

/** Rezultatul query-ului JPQL cu GROUP BY din TransactionRepository.totalsByCategory. */
public record CategoryTotal(Long categoryId, String categoryName, String color, BigDecimal total, Long count) {
}
