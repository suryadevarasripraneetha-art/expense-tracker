package com.expensetracker.report;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.YearMonth;

/** On the 1st of every month (08:00 by default): reports for the month that just ended. */
@Component
public class MonthlyReportJob {

    private final MonthlyReportPublisher publisher;
    private final Clock clock;

    public MonthlyReportJob(MonthlyReportPublisher publisher, Clock clock) {
        this.publisher = publisher;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.jobs.monthly-report-cron}")
    public void run() {
        publisher.publishAll(YearMonth.now(clock).minusMonths(1));
    }
}
