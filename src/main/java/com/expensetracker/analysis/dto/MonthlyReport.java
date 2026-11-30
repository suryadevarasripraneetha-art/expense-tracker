package com.expensetracker.analysis.dto;

import com.expensetracker.budget.dto.BudgetStatus;
import com.expensetracker.savings.dto.SavingsGoalResponse;

import java.util.List;

/**
 * Everything about one month in one response: the basis for the monthly email in phase 6.
 * The summary's previousPeriod is the previous calendar month.
 */
public record MonthlyReport(String month, Summary summary, List<CategoryBreakdown> byCategory,
                            List<TrendPoint> weekly, List<BudgetStatus> budgets,
                            List<SavingsGoalResponse> savingsGoals, List<String> highlights) {
}
