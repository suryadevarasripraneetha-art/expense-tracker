package com.expensetracker.report;

import com.expensetracker.analysis.MonthlyReportService;
import com.expensetracker.analysis.dto.MonthlyReport;
import com.expensetracker.mail.EmailTemplates;
import com.expensetracker.mail.MailService;
import com.expensetracker.notification.NotificationService;
import com.expensetracker.notification.NotificationType;
import com.expensetracker.user.User;
import com.expensetracker.user.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Builds, stores, notifies and emails the monthly report for users.
 * Idempotent: running it twice for the same month does nothing the second time.
 */
@Slf4j
@Service
public class MonthlyReportPublisher {

    private static final DateTimeFormatter MONTH_NAME = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private final MonthlyReportService reportService;
    private final ReportSnapshotRepository snapshots;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final MailService mailService;
    private final EmailTemplates templates;

    public MonthlyReportPublisher(MonthlyReportService reportService, ReportSnapshotRepository snapshots,
                                  UserRepository userRepository, NotificationService notificationService,
                                  MailService mailService, EmailTemplates templates) {
        this.reportService = reportService;
        this.snapshots = snapshots;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.mailService = mailService;
        this.templates = templates;
    }

    public record RunResult(String month, int usersChecked, int reportsCreated, int emailsSent) {
    }

    public RunResult publishAll(YearMonth month) {
        int created = 0;
        int emailed = 0;
        var userIds = userRepository.findEnabledUserIds();
        for (Long userId : userIds) {
            try {
                Outcome outcome = publishFor(userId, month);
                if (outcome != Outcome.SKIPPED) created++;
                if (outcome == Outcome.CREATED_AND_EMAILED) emailed++;
            } catch (Exception e) {
                log.error("Monthly report for user {} failed: {}", userId, e.getMessage(), e);
            }
        }
        log.info("Monthly reports for {}: {} created, {} emailed ({} users checked)", month, created, emailed, userIds.size());
        return new RunResult(month.toString(), userIds.size(), created, emailed);
    }

    enum Outcome { SKIPPED, CREATED, CREATED_AND_EMAILED }

    Outcome publishFor(Long userId, YearMonth month) {
        if (snapshots.existsByUserIdAndMonth(userId, month.toString())) {
            return Outcome.SKIPPED; // already done (job ran twice, or was re-triggered)
        }
        User user = userRepository.findById(userId).orElse(null);
        if (user == null || !user.isEnabled()) {
            return Outcome.SKIPPED;
        }
        MonthlyReport report = reportService.report(userId, month);
        if (report.summary().expenseCount() == 0 && report.summary().totalIncome().signum() == 0) {
            return Outcome.SKIPPED; // nothing recorded: no empty report email
        }

        ReportSnapshot snapshot = new ReportSnapshot();
        snapshot.setUserId(userId);
        snapshot.setMonth(month.toString());
        snapshot.setGeneratedAt(Instant.now());
        snapshot.setEmailed(user.isMonthlyReportEmail());
        snapshot.setReport(report);
        try {
            snapshots.insert(snapshot);
        } catch (DuplicateKeyException e) {
            return Outcome.SKIPPED; // another run inserted it at the same moment (unique index)
        }

        String monthName = MONTH_NAME.format(month);
        notificationService.notify(userId, NotificationType.MONTHLY_REPORT, "Your " + monthName + " summary is ready",
                String.join(" ", report.highlights()), "report:" + month);
        if (user.isMonthlyReportEmail()) {
            mailService.send(templates.monthlyReport(user.getEmail(), user.getFullName(), report));
            return Outcome.CREATED_AND_EMAILED;
        }
        return Outcome.CREATED;
    }
}
