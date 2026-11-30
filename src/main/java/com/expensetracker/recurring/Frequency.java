package com.expensetracker.recurring;

import java.time.LocalDate;

/**
 * How often a recurring expense repeats. The n-th occurrence is always computed
 * from the START date (start + n months), never from the previous occurrence:
 * 31 Jan -> 28 Feb -> 31 Mar. (Adding a month to 28 Feb would drift to 28 Mar.)
 */
public enum Frequency {
    WEEKLY {
        @Override public LocalDate occurrence(LocalDate start, int n) { return start.plusWeeks(n); }
    },
    MONTHLY {
        @Override public LocalDate occurrence(LocalDate start, int n) { return start.plusMonths(n); }
    },
    YEARLY {
        @Override public LocalDate occurrence(LocalDate start, int n) { return start.plusYears(n); }
    };

    public abstract LocalDate occurrence(LocalDate start, int n);

    /** Index of the first occurrence on or after {@code date}. */
    public int firstIndexOnOrAfter(LocalDate start, LocalDate date) {
        int n = 0;
        while (occurrence(start, n).isBefore(date)) {
            n++;
        }
        return n;
    }
}
