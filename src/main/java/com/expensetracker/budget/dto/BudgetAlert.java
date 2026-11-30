package com.expensetracker.budget.dto;

import com.expensetracker.budget.AlertLevel;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Returned together with a saved expense when a budget is at/over its warning
 * threshold. The frontend shows {@code message} as a popup.
 */
public record BudgetAlert(Long budgetId, String budgetName, AlertLevel level, BigDecimal limit, BigDecimal spent,
                          BigDecimal percentUsed, LocalDate periodStart, LocalDate periodEnd, String message) {
}
