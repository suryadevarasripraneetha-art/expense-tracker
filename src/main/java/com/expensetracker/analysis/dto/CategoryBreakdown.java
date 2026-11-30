package com.expensetracker.analysis.dto;

import java.math.BigDecimal;

/** Spending in one category and its share of all spending in the period. */
public record CategoryBreakdown(Long categoryId, String name, String color, BigDecimal total,
                                long expenseCount, BigDecimal percentOfSpending) {
}
