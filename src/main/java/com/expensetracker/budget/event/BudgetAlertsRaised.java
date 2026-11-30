package com.expensetracker.budget.event;

import com.expensetracker.budget.dto.BudgetAlert;

import java.util.List;

/** Published when saving an expense put one or more budgets at WARNING or EXCEEDED. */
public record BudgetAlertsRaised(Long userId, List<BudgetAlert> alerts) {
}
