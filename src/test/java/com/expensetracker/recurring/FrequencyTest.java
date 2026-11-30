package com.expensetracker.recurring;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class FrequencyTest {

    @Test
    void monthlyFromThe31stDoesNotDrift() {
        LocalDate start = LocalDate.of(2027, 1, 31);
        assertThat(Frequency.MONTHLY.occurrence(start, 1)).isEqualTo(LocalDate.of(2027, 2, 28));
        assertThat(Frequency.MONTHLY.occurrence(start, 2)).isEqualTo(LocalDate.of(2027, 3, 31)); // back to the 31st
        assertThat(Frequency.MONTHLY.occurrence(start, 3)).isEqualTo(LocalDate.of(2027, 4, 30));
    }

    @Test
    void yearlyOnLeapDay() {
        LocalDate start = LocalDate.of(2028, 2, 29);
        assertThat(Frequency.YEARLY.occurrence(start, 1)).isEqualTo(LocalDate.of(2029, 2, 28));
        assertThat(Frequency.YEARLY.occurrence(start, 4)).isEqualTo(LocalDate.of(2032, 2, 29));
    }

    @Test
    void weekly() {
        assertThat(Frequency.WEEKLY.occurrence(LocalDate.of(2026, 12, 28), 1)).isEqualTo(LocalDate.of(2027, 1, 4));
    }

    @Test
    void firstOccurrenceOnOrAfterADate() {
        LocalDate start = LocalDate.of(2026, 1, 15);
        assertThat(Frequency.MONTHLY.firstIndexOnOrAfter(start, LocalDate.of(2026, 1, 15))).isZero();
        assertThat(Frequency.MONTHLY.firstIndexOnOrAfter(start, LocalDate.of(2026, 11, 16))).isEqualTo(11); // 15 Dec
        assertThat(Frequency.MONTHLY.firstIndexOnOrAfter(start, LocalDate.of(2026, 11, 15))).isEqualTo(10); // 15 Nov
    }
}
