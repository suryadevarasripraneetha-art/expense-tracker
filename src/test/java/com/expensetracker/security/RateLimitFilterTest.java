package com.expensetracker.security;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/** The sliding-window maths, with explicit timestamps instead of waiting in real time. */
class RateLimitFilterTest {

    private final RateLimitFilter filter = new RateLimitFilter(true);
    private final RateLimitFilter.Rule rule = new RateLimitFilter.Rule("/test", 3, Duration.ofSeconds(60));

    @Test
    void allowsUpToTheLimitInsideTheWindow() {
        long t = 1_000_000;
        assertThat(filter.tryAcquire(rule, "1.1.1.1", t)).isZero();
        assertThat(filter.tryAcquire(rule, "1.1.1.1", t + 1_000)).isZero();
        assertThat(filter.tryAcquire(rule, "1.1.1.1", t + 2_000)).isZero();

        long retryAfter = filter.tryAcquire(rule, "1.1.1.1", t + 10_000);   // 4th within 60 s
        assertThat(retryAfter).isEqualTo(50);                                 // oldest leaves the window at t+60s
    }

    @Test
    void slotsFreeUpAsOldRequestsLeaveTheWindow() {
        long t = 1_000_000;
        for (int i = 0; i < 3; i++) filter.tryAcquire(rule, "1.1.1.1", t);
        assertThat(filter.tryAcquire(rule, "1.1.1.1", t + 59_999)).isPositive();
        assertThat(filter.tryAcquire(rule, "1.1.1.1", t + 60_000)).isZero();
    }

    @Test
    void eachIpHasItsOwnBudget() {
        long t = 1_000_000;
        for (int i = 0; i < 3; i++) filter.tryAcquire(rule, "1.1.1.1", t);
        assertThat(filter.tryAcquire(rule, "2.2.2.2", t)).isZero();
    }
}
