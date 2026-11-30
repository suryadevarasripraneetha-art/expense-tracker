package com.expensetracker.budget.dto;

import com.expensetracker.budget.Budget;
import com.expensetracker.budget.BudgetPeriod;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BudgetResponse(Long id, String name, BigDecimal amount, Long categoryId, String categoryName,
                             BudgetPeriod period, LocalDate startDate, LocalDate endDate,
                             int alertThresholdPercent, boolean active) {

    public static BudgetResponse from(Budget b) {
        return new BudgetResponse(b.getId(), b.getName(), b.getAmount(),
                b.getCategory() == null ? null : b.getCategory().getId(),
                b.getCategory() == null ? "All spending" : b.getCategory().getName(),
                b.getPeriod(), b.getStartDate(), b.getEndDate(), b.getAlertThresholdPercent(), b.isActive());
    }
}
