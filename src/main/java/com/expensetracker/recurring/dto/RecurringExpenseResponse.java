package com.expensetracker.recurring.dto;

import com.expensetracker.expense.PaymentMethod;
import com.expensetracker.recurring.Frequency;
import com.expensetracker.recurring.RecurringExpense;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RecurringExpenseResponse(Long id, BigDecimal amount, Long categoryId, String categoryName,
                                       String description, PaymentMethod paymentMethod, Frequency frequency,
                                       LocalDate startDate, LocalDate endDate, LocalDate nextRunDate,
                                       int occurrencesGenerated, boolean active) {

    public static RecurringExpenseResponse from(RecurringExpense r) {
        return new RecurringExpenseResponse(r.getId(), r.getAmount(), r.getCategory().getId(), r.getCategory().getName(),
                r.getDescription(), r.getPaymentMethod(), r.getFrequency(), r.getStartDate(), r.getEndDate(),
                r.getNextRunDate(), r.getOccurrencesGenerated(), r.isActive());
    }
}
