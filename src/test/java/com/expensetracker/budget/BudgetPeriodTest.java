package com.expensetracker.budget;

import com.expensetracker.common.DateRange;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/** Plain unit tests for the period rules and alert levels: no Spring, no database. */
class BudgetPeriodTest {

    @ParameterizedTest(name = "{0} is in the week {1} .. {2}")
    @CsvSource({
            "2026-11-30, 2026-11-30, 2026-12-06",   // a Monday starts its own week
            "2026-12-06, 2026-11-30, 2026-12-06",   // Sunday belongs to the week before
            "2026-12-31, 2026-12-28, 2027-01-03"    // weeks can cross the new year
    })
    void weeklyRunsMondayToSunday(LocalDate day, LocalDate monday, LocalDate sunday) {
        assertThat(BudgetPeriod.WEEKLY.rangeFor(day, null, null)).isEqualTo(new DateRange(monday, sunday));
    }

    @ParameterizedTest(name = "{0} -> month ends {1}")
    @CsvSource({
            "2026-02-14, 2026-02-28",
            "2028-02-14, 2028-02-29",   // leap year
            "2026-04-30, 2026-04-30",
            "2026-12-01, 2026-12-31"
    })
    void monthlyIsTheCalendarMonth(LocalDate day, LocalDate lastDay) {
        DateRange range = BudgetPeriod.MONTHLY.rangeFor(day, null, null);
        assertThat(range.from()).isEqualTo(day.withDayOfMonth(1));
        assertThat(range.to()).isEqualTo(lastDay);
    }

    @Test
    void customUsesTheChosenDates() {
        LocalDate start = LocalDate.of(2026, 12, 20);
        LocalDate end = LocalDate.of(2027, 1, 5);
        DateRange range = BudgetPeriod.CUSTOM.rangeFor(LocalDate.of(2026, 12, 25), start, end);
        assertThat(range).isEqualTo(new DateRange(start, end));
        assertThat(range.days()).isEqualTo(17);
    }

    @ParameterizedTest(name = "spent {0} of 1000, threshold 80% -> {1}")
    @CsvSource({
            "0, OK",
            "799.99, OK",
            "800.00, WARNING",     // exactly at the threshold
            "1000.00, WARNING",    // exactly at the limit is not "above" it
            "1000.01, EXCEEDED"
    })
    void alertLevels(BigDecimal spent, AlertLevel expected) {
        assertThat(BudgetService.levelFor(spent, new BigDecimal("1000.00"), 80)).isEqualTo(expected);
    }

    @Test
    void previousRangeHasTheSameLength() {
        DateRange november = new DateRange(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));
        assertThat(november.previous()).isEqualTo(new DateRange(LocalDate.of(2026, 10, 2), LocalDate.of(2026, 10, 31)));
    }
}
