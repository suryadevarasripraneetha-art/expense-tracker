package com.expensetracker.expense;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Optional search filters from the query string, e.g.
 * /api/expenses?from=2026-11-01&to=2026-11-30&categoryId=1&minAmount=100&q=pizza
 * Spring binds query parameters to this record's components by name.
 */
public record ExpenseFilter(LocalDate from,
                            LocalDate to,
                            Long categoryId,
                            BigDecimal minAmount,
                            BigDecimal maxAmount,
                            PaymentMethod paymentMethod,
                            String q) {
}
