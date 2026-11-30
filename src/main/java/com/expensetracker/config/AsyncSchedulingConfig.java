package com.expensetracker.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * {@code @EnableAsync}: methods marked {@code @Async} run on a background thread
 * (Spring Boot's task executor; with virtual threads enabled, each task gets one).
 * {@code @EnableScheduling}: methods marked {@code @Scheduled} run on a timer/cron.
 */
@Configuration
@EnableAsync
@EnableScheduling
public class AsyncSchedulingConfig {
}
