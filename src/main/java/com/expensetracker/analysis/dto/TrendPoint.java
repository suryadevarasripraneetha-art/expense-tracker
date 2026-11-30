package com.expensetracker.analysis.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One point of a chart: income, expenses and net for one day / week / month. */
public record TrendPoint(LocalDate periodStart, LocalDate periodEnd, String label,
                         BigDecimal income, BigDecimal expenses, BigDecimal net) {
}
