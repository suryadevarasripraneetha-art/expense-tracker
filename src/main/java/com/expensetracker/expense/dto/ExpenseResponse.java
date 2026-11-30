package com.expensetracker.expense.dto;

import com.expensetracker.expense.Expense;
import com.expensetracker.expense.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExpenseResponse(Long id, BigDecimal amount, LocalDate spentOn, String description,
                              PaymentMethod paymentMethod, Long categoryId, String categoryName, String categoryColor) {

    public static ExpenseResponse from(Expense expense) {
        return new ExpenseResponse(expense.getId(), expense.getAmount(), expense.getSpentOn(),
                expense.getDescription(), expense.getPaymentMethod(), expense.getCategory().getId(),
                expense.getCategory().getName(), expense.getCategory().getColor());
    }
}
