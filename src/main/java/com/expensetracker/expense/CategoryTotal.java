package com.expensetracker.expense;

import java.math.BigDecimal;

/** One row of "spending per category" (JPQL constructor expression). */
public record CategoryTotal(Long categoryId, String name, String color, BigDecimal total, Long count) {
}
