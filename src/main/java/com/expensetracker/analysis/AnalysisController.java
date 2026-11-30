package com.expensetracker.analysis;

import com.expensetracker.analysis.dto.CategoryBreakdown;
import com.expensetracker.analysis.dto.MonthlyReport;
import com.expensetracker.analysis.dto.Summary;
import com.expensetracker.analysis.dto.TrendPoint;
import com.expensetracker.common.DateRange;
import com.expensetracker.common.exception.BusinessException;
import com.expensetracker.security.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

@Tag(name = "Analysis", description = "Where the money goes: totals, categories, trends, monthly report")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/analysis")
public class AnalysisController {

    private static final long MAX_DAYS = 3660;      // about 10 years
    private static final long MAX_DAILY_POINTS = 366;

    private final AnalysisService analysisService;
    private final MonthlyReportService monthlyReportService;
    private final Clock clock;

    public AnalysisController(AnalysisService analysisService, MonthlyReportService monthlyReportService, Clock clock) {
        this.analysisService = analysisService;
        this.monthlyReportService = monthlyReportService;
        this.clock = clock;
    }

    @Operation(summary = "Totals for a date range",
            description = "?from=2026-11-01&to=2026-11-30 (default: this month). Compared with the equally long period just before.")
    @GetMapping("/summary")
    public Summary summary(@CurrentUserId Long userId,
                           @RequestParam(required = false) LocalDate from,
                           @RequestParam(required = false) LocalDate to) {
        DateRange range = range(from, to);
        return analysisService.summary(userId, range, range.previous());
    }

    @Operation(summary = "Spending per category", description = "Biggest first, with % of total spending")
    @GetMapping("/by-category")
    public List<CategoryBreakdown> byCategory(@CurrentUserId Long userId,
                                              @RequestParam(required = false) LocalDate from,
                                              @RequestParam(required = false) LocalDate to) {
        return analysisService.byCategory(userId, range(from, to));
    }

    @Operation(summary = "Income vs expenses over time", description = "granularity = DAY, WEEK (default) or MONTH")
    @GetMapping("/trend")
    public List<TrendPoint> trend(@CurrentUserId Long userId,
                                  @RequestParam(required = false) LocalDate from,
                                  @RequestParam(required = false) LocalDate to,
                                  @RequestParam(defaultValue = "WEEK") Granularity granularity) {
        DateRange range = range(from, to);
        if (granularity == Granularity.DAY && range.days() > MAX_DAILY_POINTS) {
            throw new BusinessException("DAY granularity supports at most " + MAX_DAILY_POINTS + " days; use WEEK or MONTH");
        }
        return analysisService.trend(userId, range, granularity);
    }

    @Operation(summary = "Full report for one month", description = "?month=2026-11 (default: this month)")
    @GetMapping("/monthly-report")
    public MonthlyReport monthlyReport(@CurrentUserId Long userId, @RequestParam(required = false) YearMonth month) {
        return monthlyReportService.report(userId, month);
    }

    /** Missing dates default to the current month; the range must be ordered and not absurdly long. */
    private DateRange range(LocalDate from, LocalDate to) {
        YearMonth thisMonth = YearMonth.now(clock);
        LocalDate start = from != null ? from : (to != null ? to.withDayOfMonth(1) : thisMonth.atDay(1));
        LocalDate end = to != null ? to : (from != null ? YearMonth.from(from).atEndOfMonth() : thisMonth.atEndOfMonth());
        if (start.isAfter(end)) {
            throw new BusinessException("'from' must be on or before 'to'");
        }
        DateRange range = new DateRange(start, end);
        if (range.days() > MAX_DAYS) {
            throw new BusinessException("Date range too long (max " + MAX_DAYS + " days)");
        }
        return range;
    }
}
