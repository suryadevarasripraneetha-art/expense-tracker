package com.expensetracker.analysis;

import com.expensetracker.analysis.dto.CategoryBreakdown;
import com.expensetracker.analysis.dto.MonthlyReport;
import com.expensetracker.analysis.dto.Summary;
import com.expensetracker.analysis.dto.TrendPoint;
import com.expensetracker.budget.AlertLevel;
import com.expensetracker.budget.BudgetService;
import com.expensetracker.budget.dto.BudgetStatus;
import com.expensetracker.common.DateRange;
import com.expensetracker.common.Money;
import com.expensetracker.savings.SavingsGoalService;
import com.expensetracker.savings.dto.SavingsGoalResponse;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Builds the monthly report from the other services.
 * <p>
 * It's a separate class on purpose: if this code lived inside AnalysisService and
 * called {@code this.summary(...)}, the call would skip the Spring proxy and the
 * cache would be ignored ("self-invocation"). Calling another bean goes through its proxy.
 */
@Service
public class MonthlyReportService {

    private static final DateTimeFormatter MONTH_NAME = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private final AnalysisService analysisService;
    private final BudgetService budgetService;
    private final SavingsGoalService savingsGoalService;
    private final Clock clock;

    public MonthlyReportService(AnalysisService analysisService, BudgetService budgetService,
                                SavingsGoalService savingsGoalService, Clock clock) {
        this.analysisService = analysisService;
        this.budgetService = budgetService;
        this.savingsGoalService = savingsGoalService;
        this.clock = clock;
    }

    public MonthlyReport report(Long userId, YearMonth month) {
        YearMonth target = month != null ? month : YearMonth.now(clock);
        DateRange range = new DateRange(target.atDay(1), target.atEndOfMonth());
        YearMonth previousMonth = target.minusMonths(1);
        DateRange previous = new DateRange(previousMonth.atDay(1), previousMonth.atEndOfMonth());

        Summary summary = analysisService.summary(userId, range, previous);
        List<CategoryBreakdown> byCategory = analysisService.byCategory(userId, range);
        List<TrendPoint> weekly = analysisService.trend(userId, range, Granularity.WEEK);

        // Budgets as they stood at the end of the month (or today, for the current month).
        LocalDate today = LocalDate.now(clock);
        LocalDate asOf = range.to().isAfter(today) ? today : range.to();
        List<BudgetStatus> budgets = budgetService.statuses(userId, asOf);
        List<SavingsGoalResponse> goals = savingsGoalService.list(userId);

        return new MonthlyReport(target.toString(), summary, byCategory, weekly, budgets, goals,
                highlights(summary, byCategory, budgets, previousMonth));
    }

    /** Plain-English sentences for the top of the report / email. */
    static List<String> highlights(Summary s, List<CategoryBreakdown> byCategory, List<BudgetStatus> budgets,
                                   YearMonth previousMonth) {
        List<String> lines = new ArrayList<>();
        if (s.expenseCount() == 0 && s.totalIncome().signum() == 0) {
            lines.add("No income or expenses recorded this month.");
            return lines;
        }
        if (s.totalIncome().signum() > 0) {
            lines.add(s.netSavings().signum() >= 0
                    ? "You saved %s, which is %s%% of your income.".formatted(Money.format(s.netSavings()), s.savingsRatePercent())
                    : "You spent %s more than you earned.".formatted(Money.format(s.netSavings().negate())));
        }
        if (!byCategory.isEmpty()) {
            CategoryBreakdown top = byCategory.getFirst();
            lines.add("Biggest spending: %s, %s (%s%% of spending).".formatted(top.name(), Money.format(top.total()),
                    top.percentOfSpending()));
        }
        BigDecimal change = s.previousPeriod().expensesChangePercent();
        if (change != null) {
            String month = MONTH_NAME.format(previousMonth);
            lines.add(change.signum() > 0 ? "Spending is up %s%% compared with %s.".formatted(change, month)
                    : change.signum() < 0 ? "Spending is down %s%% compared with %s.".formatted(change.negate(), month)
                    : "Spending is the same as in %s.".formatted(month));
        }
        budgets.stream().filter(b -> b.level() == AlertLevel.EXCEEDED).forEach(b ->
                lines.add("Budget exceeded: %s (%s of %s).".formatted(b.name(), Money.format(b.spent()), Money.format(b.limit()))));
        return lines;
    }
}
