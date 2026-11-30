package com.expensetracker.analysis.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** The comparison period's totals; change percentages are null when the previous value was 0. */
public record PeriodComparison(LocalDate from, LocalDate to, BigDecimal totalIncome, BigDecimal totalExpenses,
                               BigDecimal incomeChangePercent, BigDecimal expensesChangePercent) {
}
