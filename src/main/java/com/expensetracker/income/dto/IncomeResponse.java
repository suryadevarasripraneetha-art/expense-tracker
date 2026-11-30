package com.expensetracker.income.dto;

import com.expensetracker.income.Income;

import java.math.BigDecimal;
import java.time.LocalDate;

public record IncomeResponse(Long id, BigDecimal amount, String source, LocalDate receivedOn, String note) {

    public static IncomeResponse from(Income income) {
        return new IncomeResponse(income.getId(), income.getAmount(), income.getSource(),
                income.getReceivedOn(), income.getNote());
    }
}
