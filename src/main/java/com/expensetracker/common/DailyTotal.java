package com.expensetracker.common;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One row of a "GROUP BY date" query. Created directly by JPQL:
 * {@code select new com.expensetracker.common.DailyTotal(e.spentOn, sum(e.amount)) ...}
 * (a "constructor expression" / DTO projection: no entities loaded at all).
 */
public record DailyTotal(LocalDate date, BigDecimal total) {
}
