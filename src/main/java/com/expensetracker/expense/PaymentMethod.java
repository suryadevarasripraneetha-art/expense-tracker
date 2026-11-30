package com.expensetracker.expense;

/** How an expense was paid (optional). Stored as text; the DB CHECK constraint lists the same values. */
public enum PaymentMethod {
    CASH,
    CARD,
    UPI,
    BANK_TRANSFER,
    OTHER
}
