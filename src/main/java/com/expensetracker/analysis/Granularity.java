package com.expensetracker.analysis;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;

/** Size of each point in a trend chart. */
public enum Granularity {

    DAY {
        @Override LocalDate bucketStart(LocalDate date) { return date; }
        @Override LocalDate nextBucket(LocalDate start) { return start.plusDays(1); }
        @Override String label(LocalDate start) { return start.toString(); }
    },
    WEEK {
        @Override LocalDate bucketStart(LocalDate date) { return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)); }
        @Override LocalDate nextBucket(LocalDate start) { return start.plusWeeks(1); }
        @Override String label(LocalDate start) { return "Week of " + SHORT.format(start); }
    },
    MONTH {
        @Override LocalDate bucketStart(LocalDate date) { return date.withDayOfMonth(1); }
        @Override LocalDate nextBucket(LocalDate start) { return start.plusMonths(1); }
        @Override String label(LocalDate start) { return MONTH_YEAR.format(start); }
    };

    private static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter MONTH_YEAR = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

    /** First day of the bucket containing the date (Monday for weeks, the 1st for months). */
    abstract LocalDate bucketStart(LocalDate date);

    /** First day of the following bucket. */
    abstract LocalDate nextBucket(LocalDate start);

    abstract String label(LocalDate start);
}
