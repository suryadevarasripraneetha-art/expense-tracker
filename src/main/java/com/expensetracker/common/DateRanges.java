package com.expensetracker.common;

import com.expensetracker.common.exception.BusinessException;

import java.time.LocalDate;

/** Defaults and checks for optional ?from=&to= filters. */
public final class DateRanges {

    /** Far enough in the past/future for "no limit", but still valid PostgreSQL dates. */
    public static final LocalDate EARLIEST = LocalDate.of(1900, 1, 1);
    public static final LocalDate LATEST = LocalDate.of(9999, 12, 31);

    private DateRanges() {
    }

    public static LocalDate fromOrEarliest(LocalDate from) {
        return from == null ? EARLIEST : from;
    }

    public static LocalDate toOrLatest(LocalDate to) {
        return to == null ? LATEST : to;
    }

    public static void requireOrdered(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BusinessException("'from' must be on or before 'to'");
        }
    }
}
