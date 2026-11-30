package com.expensetracker.budget.dto;

import com.expensetracker.budget.AlertLevel;
import com.expensetracker.budget.BudgetPeriod;

import java.math.BigDecimal;
import java.time.LocalDate;

/** How a budget is doing in its current window. remaining is negative once exceeded. */
public record BudgetStatus(Long budgetId, String name, Long categoryId, String categoryName, BudgetPeriod period,
                           LocalDate periodStart, LocalDate periodEnd, BigDecimal limit, BigDecimal spent,
                           BigDecimal remaining, BigDecimal percentUsed, AlertLevel level) {
}
