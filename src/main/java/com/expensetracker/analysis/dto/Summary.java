package com.expensetracker.analysis.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Headline numbers for a date range.
 *
 * @param savingsRatePercent net savings as % of income (null when there was no income)
 * @param averageDailySpend  total expenses / number of days in the range
 */
public record Summary(LocalDate from, LocalDate to, long days,
                      BigDecimal totalIncome, BigDecimal totalExpenses, BigDecimal netSavings,
                      BigDecimal savingsRatePercent, long expenseCount, BigDecimal averageDailySpend,
                      List<CategoryBreakdown> topCategories, PeriodComparison previousPeriod) {
}
