package com.expensetracker.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * "Today" comes from an injectable Clock instead of LocalDate.now() scattered in code.
 * Tests (or a future per-user time zone) can swap in a fixed or different clock.
 */
@Configuration
public class ClockConfig {

    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }
}
