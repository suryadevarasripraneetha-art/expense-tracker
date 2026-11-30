package com.expensetracker.analysis;

import com.expensetracker.analysis.dto.CategoryBreakdown;
import com.expensetracker.analysis.dto.PeriodComparison;
import com.expensetracker.analysis.dto.Summary;
import com.expensetracker.analysis.dto.TrendPoint;
import com.expensetracker.common.DailyTotal;
import com.expensetracker.common.DateRange;
import com.expensetracker.common.Money;
import com.expensetracker.config.CacheConfig;
import com.expensetracker.expense.ExpenseRepository;
import com.expensetracker.income.IncomeRepository;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * Read-only reports. Results are cached per user + arguments ({@code @Cacheable});
 * IncomeService/ExpenseService clear the cache on every change ({@code @CacheEvict}).
 */
@Service
@Transactional(readOnly = true)
public class AnalysisService {

    private static final int TOP_CATEGORIES = 3;

    private final ExpenseRepository expenseRepository;
    private final IncomeRepository incomeRepository;

    public AnalysisService(ExpenseRepository expenseRepository, IncomeRepository incomeRepository) {
        this.expenseRepository = expenseRepository;
        this.incomeRepository = incomeRepository;
    }

    /** Totals for {@code range}, compared with {@code previous} (equal-length period or the previous month). */
    @Cacheable(cacheNames = CacheConfig.ANALYSIS_CACHE, key = "{'summary', #userId, #range, #previous}")
    public Summary summary(Long userId, DateRange range, DateRange previous) {
        BigDecimal income = Money.of(incomeRepository.sumBetween(userId, range.from(), range.to()));
        BigDecimal expenses = Money.of(expenseRepository.sumBetween(userId, range.from(), range.to()));
        BigDecimal net = income.subtract(expenses);
        long count = expenseRepository.countBetween(userId, range.from(), range.to());
        BigDecimal averageDaily = expenses.divide(BigDecimal.valueOf(range.days()), 2, RoundingMode.HALF_UP);

        BigDecimal prevIncome = Money.of(incomeRepository.sumBetween(userId, previous.from(), previous.to()));
        BigDecimal prevExpenses = Money.of(expenseRepository.sumBetween(userId, previous.from(), previous.to()));
        PeriodComparison comparison = new PeriodComparison(previous.from(), previous.to(), prevIncome, prevExpenses,
                changePercent(prevIncome, income), changePercent(prevExpenses, expenses));

        List<CategoryBreakdown> top = byCategory(userId, range, expenses).stream().limit(TOP_CATEGORIES).toList();
        return new Summary(range.from(), range.to(), range.days(), income, expenses, net,
                Money.percent(net, income), count, averageDaily, top, comparison);
    }

    /** Spending per category, biggest first, with each category's share of the total. */
    @Cacheable(cacheNames = CacheConfig.ANALYSIS_CACHE, key = "{'byCategory', #userId, #range}")
    public List<CategoryBreakdown> byCategory(Long userId, DateRange range) {
        BigDecimal expenses = Money.of(expenseRepository.sumBetween(userId, range.from(), range.to()));
        return byCategory(userId, range, expenses);
    }

    /**
     * Income / expenses / net per day, week or month. Buckets with no data are
     * included as zeros so charts don't skip weeks. The first and last buckets are
     * clipped to the requested range.
     */
    @Cacheable(cacheNames = CacheConfig.ANALYSIS_CACHE, key = "{'trend', #userId, #range, #granularity}")
    public List<TrendPoint> trend(Long userId, DateRange range, Granularity granularity) {
        NavigableMap<LocalDate, BigDecimal> income = toMap(incomeRepository.dailyTotals(userId, range.from(), range.to()));
        NavigableMap<LocalDate, BigDecimal> expenses = toMap(expenseRepository.dailyTotals(userId, range.from(), range.to()));

        List<TrendPoint> points = new ArrayList<>();
        for (LocalDate bucket = granularity.bucketStart(range.from()); !bucket.isAfter(range.to());
             bucket = granularity.nextBucket(bucket)) {
            LocalDate start = bucket.isBefore(range.from()) ? range.from() : bucket;
            LocalDate lastDay = granularity.nextBucket(bucket).minusDays(1);
            LocalDate end = lastDay.isAfter(range.to()) ? range.to() : lastDay;

            BigDecimal in = sum(income, start, end);
            BigDecimal out = sum(expenses, start, end);
            points.add(new TrendPoint(start, end, granularity.label(bucket), in, out, in.subtract(out)));
        }
        return points;
    }

    private List<CategoryBreakdown> byCategory(Long userId, DateRange range, BigDecimal totalExpenses) {
        return expenseRepository.categoryTotals(userId, range.from(), range.to()).stream()
                .map(c -> new CategoryBreakdown(c.categoryId(), c.name(), c.color(), Money.of(c.total()),
                        c.count(), Money.percent(c.total(), totalExpenses)))
                .toList();
    }

    private static NavigableMap<LocalDate, BigDecimal> toMap(List<DailyTotal> rows) {
        NavigableMap<LocalDate, BigDecimal> map = new TreeMap<>();
        rows.forEach(row -> map.put(row.date(), row.total()));
        return map;
    }

    /** TreeMap.subMap gives just the days inside [start, end] without scanning everything. */
    private static BigDecimal sum(NavigableMap<LocalDate, BigDecimal> byDay, LocalDate start, LocalDate end) {
        return Money.of(byDay.subMap(start, true, end, true).values().stream()
                .reduce(BigDecimal.ZERO, BigDecimal::add));
    }

    /** (current - previous) / previous * 100; null when previous is zero (no meaningful %). */
    static BigDecimal changePercent(BigDecimal previous, BigDecimal current) {
        if (previous.signum() == 0) {
            return null;
        }
        return current.subtract(previous).multiply(BigDecimal.valueOf(100)).divide(previous, 1, RoundingMode.HALF_UP);
    }
}
