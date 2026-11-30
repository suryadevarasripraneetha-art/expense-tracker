package com.expensetracker.budget;

import com.expensetracker.common.DateRange;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

/**
 * How a budget's time window is calculated. An enum with behaviour: each
 * constant implements its own rule, so there's no if/else chain anywhere else.
 */
public enum BudgetPeriod {

    /** Monday to Sunday of the week containing the date. */
    WEEKLY {
        @Override
        public DateRange rangeFor(LocalDate date, LocalDate start, LocalDate end) {
            LocalDate monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            return new DateRange(monday, monday.plusDays(6));
        }
    },

    /** 1st to last day of the month containing the date (handles 28/29/30/31 days). */
    MONTHLY {
        @Override
        public DateRange rangeFor(LocalDate date, LocalDate start, LocalDate end) {
            return new DateRange(date.withDayOfMonth(1), date.with(TemporalAdjusters.lastDayOfMonth()));
        }
    },

    /** Fixed dates chosen by the user, e.g. a holiday from 20 Dec to 5 Jan. */
    CUSTOM {
        @Override
        public DateRange rangeFor(LocalDate date, LocalDate start, LocalDate end) {
            return new DateRange(start, end);
        }
    };

    public abstract DateRange rangeFor(LocalDate date, LocalDate start, LocalDate end);
}
