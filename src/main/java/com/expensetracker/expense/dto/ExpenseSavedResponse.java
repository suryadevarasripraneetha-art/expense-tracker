package com.expensetracker.expense.dto;

import com.expensetracker.budget.dto.BudgetAlert;

import java.util.List;

/**
 * Response to creating/updating an expense: the expense plus any budget alerts
 * it triggered (empty list when all budgets are fine).
 */
public record ExpenseSavedResponse(ExpenseResponse expense, List<BudgetAlert> alerts) {
}
