package com.expensetracker.common;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/** An inclusive range of calendar dates, e.g. 2026-11-01 .. 2026-11-30. */
public record DateRange(LocalDate from, LocalDate to) {

    private static final DateTimeFormatter LABEL = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    public DateRange {
        if (from == null || to == null || from.isAfter(to)) {
            throw new IllegalArgumentException("Invalid date range " + from + " .. " + to);
        }
    }

    public boolean contains(LocalDate date) {
        return !date.isBefore(from) && !date.isAfter(to);
    }

    /** Number of days, counting both ends: 1st..30th = 30 days. */
    public long days() {
        return ChronoUnit.DAYS.between(from, to) + 1;
    }

    /** The range of the same length that ends the day before this one starts. */
    public DateRange previous() {
        return new DateRange(from.minusDays(days()), from.minusDays(1));
    }

    /** "01 Nov 2026 – 30 Nov 2026" */
    public String label() {
        return LABEL.format(from) + " – " + LABEL.format(to);
    }
}
