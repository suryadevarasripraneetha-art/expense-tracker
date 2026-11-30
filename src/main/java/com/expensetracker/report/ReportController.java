package com.expensetracker.report;

import com.expensetracker.analysis.dto.MonthlyReport;
import com.expensetracker.common.exception.ResourceNotFoundException;
import com.expensetracker.recurring.RecurringExpenseService;
import com.expensetracker.security.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

@Tag(name = "Reports", description = "Saved monthly reports (MongoDB) and admin job triggers")
@SecurityRequirement(name = "bearerAuth")
@RestController
public class ReportController {

    private final ReportSnapshotRepository snapshots;
    private final MonthlyReportPublisher publisher;
    private final RecurringExpenseService recurringExpenseService;
    private final Clock clock;

    public ReportController(ReportSnapshotRepository snapshots, MonthlyReportPublisher publisher,
                            RecurringExpenseService recurringExpenseService, Clock clock) {
        this.snapshots = snapshots;
        this.publisher = publisher;
        this.recurringExpenseService = recurringExpenseService;
        this.clock = clock;
    }

    public record SavedReport(String month, Instant generatedAt, boolean emailed) {
    }

    @Operation(summary = "My saved monthly reports", description = "Created on the 1st of each month")
    @GetMapping("/api/reports")
    public List<SavedReport> list(@CurrentUserId Long userId) {
        return snapshots.findSummariesByUserId(userId).stream()
                .map(s -> new SavedReport(s.getMonth(), s.getGeneratedAt(), s.isEmailed()))
                .toList();
    }

    @Operation(summary = "One saved monthly report", description = "month like 2026-11")
    @GetMapping("/api/reports/{month}")
    public MonthlyReport get(@CurrentUserId Long userId, @PathVariable YearMonth month) {
        return snapshots.findByUserIdAndMonth(userId, month.toString())
                .map(ReportSnapshot::getReport)
                .orElseThrow(() -> new ResourceNotFoundException("No saved report for " + month));
    }

    // ------------------------------------------------------------------ admin: run jobs now

    @Operation(summary = "Admin: run the monthly report job now", description = "Default: last month. Idempotent.")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/api/admin/jobs/monthly-reports")
    public MonthlyReportPublisher.RunResult runMonthlyReports(@RequestParam(required = false) YearMonth month) {
        return publisher.publishAll(month != null ? month : YearMonth.now(clock).minusMonths(1));
    }

    @Operation(summary = "Admin: run the recurring-expenses job now", description = "?date= processes as if it were that day (default today)")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/api/admin/jobs/recurring-expenses")
    public Map<String, Object> runRecurring(@RequestParam(required = false) LocalDate date) {
        LocalDate day = date != null ? date : LocalDate.now(clock);
        return Map.of("date", day.toString(), "expensesCreated", recurringExpenseService.processDue(day));
    }
}
