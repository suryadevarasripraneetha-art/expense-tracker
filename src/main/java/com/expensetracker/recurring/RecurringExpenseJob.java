package com.expensetracker.recurring;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Runs every day (cron from app.jobs.recurring-expenses-cron, default 00:05).
 * <p>
 * Note for production: with several app instances, every instance would run this
 * job. A lock (e.g. ShedLock, or a database row lock) makes only one of them run it.
 */
@Slf4j
@Component
public class RecurringExpenseJob {

    private final RecurringExpenseService service;
    private final Clock clock;

    public RecurringExpenseJob(RecurringExpenseService service, Clock clock) {
        this.service = service;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.jobs.recurring-expenses-cron}")
    public void run() {
        int created = service.processDue(LocalDate.now(clock));
        log.info("Recurring expenses job: {} expense(s) created", created);
    }
}
