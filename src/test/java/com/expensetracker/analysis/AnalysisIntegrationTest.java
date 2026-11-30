package com.expensetracker.analysis;

import com.expensetracker.support.IntegrationTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fixed data set (all numbers below are worked out by hand):
 *
 *   October:   income 50,000 (Oct 10)     expenses: Food 10,000 (Oct 10)
 *   November:  income 60,000 (Nov 1)      expenses: Food 12,000 (Nov 3)
 *                     5,000 (Nov 15)                Rent 15,000 (Nov 5)
 *                                                   Transport 3,000 (Nov 12)
 */
class AnalysisIntegrationTest extends IntegrationTestSupport {

    private String token;
    private long food;

    @BeforeEach
    void seed() {
        token = newUser("ana@example.com");
        food = categoryId(token, "Food & Dining");
        long rent = categoryId(token, "Rent & Housing");
        long transport = categoryId(token, "Transport");

        income("50000", "2026-10-10");
        income("60000", "2026-11-01");
        income("5000", "2026-11-15");
        createExpense(token, food, "10000", "2026-10-10", "October food");
        createExpense(token, food, "12000", "2026-11-03", "November food");
        createExpense(token, rent, "15000", "2026-11-05", "Rent");
        createExpense(token, transport, "3000", "2026-11-12", "Metro card");
    }

    private void income(String amount, String date) {
        assertThat(post(token, "/api/incomes", """
                {"amount": %s, "source": "Salary", "receivedOn": "%s"}""".formatted(amount, date))).hasStatus(201);
    }

    @Test
    void summaryForNovember() {
        MvcTestResult s = get(token, "/api/analysis/summary?from=2026-11-01&to=2026-11-30");

        assertThat(s).hasStatusOk();
        assertThat(s).bodyJson().extractingPath("$.days").isEqualTo(30);
        assertThat(s).bodyJson().extractingPath("$.totalIncome").isEqualTo(65000.0);
        assertThat(s).bodyJson().extractingPath("$.totalExpenses").isEqualTo(30000.0);
        assertThat(s).bodyJson().extractingPath("$.netSavings").isEqualTo(35000.0);
        assertThat(s).bodyJson().extractingPath("$.savingsRatePercent").isEqualTo(53.8);   // 35000 / 65000
        assertThat(s).bodyJson().extractingPath("$.expenseCount").isEqualTo(3);
        assertThat(s).bodyJson().extractingPath("$.averageDailySpend").isEqualTo(1000.0);
        assertThat(s).bodyJson().extractingPath("$.topCategories[0].name").isEqualTo("Rent & Housing");
        // Previous period = the 30 days before: 02 Oct .. 31 Oct.
        assertThat(s).bodyJson().extractingPath("$.previousPeriod.from").isEqualTo("2026-10-02");
        assertThat(s).bodyJson().extractingPath("$.previousPeriod.totalExpenses").isEqualTo(10000.0);
        assertThat(s).bodyJson().extractingPath("$.previousPeriod.expensesChangePercent").isEqualTo(200.0);
        assertThat(s).bodyJson().extractingPath("$.previousPeriod.incomeChangePercent").isEqualTo(30.0);
    }

    @Test
    void spendingByCategoryWithShares() {
        MvcTestResult r = get(token, "/api/analysis/by-category?from=2026-11-01&to=2026-11-30");

        List<String> names = read(r, "$[*].name");
        assertThat(names).containsExactly("Rent & Housing", "Food & Dining", "Transport");
        List<Double> shares = read(r, "$[*].percentOfSpending");
        assertThat(shares).containsExactly(50.0, 40.0, 10.0);
    }

    @Test
    void weeklyTrendFillsEmptyWeeksAndClipsTheEdges() {
        MvcTestResult r = get(token, "/api/analysis/trend?from=2026-11-01&to=2026-11-30&granularity=WEEK");

        // Nov 1 is a Sunday: the first "week" is just that day; Nov 30 (Monday) is the last.
        List<String> starts = read(r, "$[*].periodStart");
        assertThat(starts).containsExactly("2026-11-01", "2026-11-02", "2026-11-09", "2026-11-16", "2026-11-23", "2026-11-30");
        List<Double> expenses = read(r, "$[*].expenses");
        assertThat(expenses).containsExactly(0.0, 27000.0, 3000.0, 0.0, 0.0, 0.0);
        List<Double> income = read(r, "$[*].income");
        assertThat(income).containsExactly(60000.0, 0.0, 5000.0, 0.0, 0.0, 0.0);
    }

    @Test
    void monthlyTrend() {
        MvcTestResult r = get(token, "/api/analysis/trend?from=2026-10-01&to=2026-11-30&granularity=MONTH");

        List<String> labels = read(r, "$[*].label");
        assertThat(labels).containsExactly("Oct 2026", "Nov 2026");
        List<Double> net = read(r, "$[*].net");
        assertThat(net).containsExactly(40000.0, 35000.0);
    }

    @Test
    void monthlyReportComparesWithPreviousMonthAndListsHighlights() {
        assertThat(post(token, "/api/budgets", """
                {"name": "Food budget", "amount": 10000, "categoryId": %d, "period": "MONTHLY"}""".formatted(food)))
                .hasStatus(201);

        MvcTestResult r = get(token, "/api/analysis/monthly-report?month=2026-11");

        assertThat(r).hasStatusOk();
        assertThat(r).bodyJson().extractingPath("$.month").isEqualTo("2026-11");
        assertThat(r).bodyJson().extractingPath("$.summary.previousPeriod.from").isEqualTo("2026-10-01"); // calendar month
        assertThat(r).bodyJson().extractingPath("$.summary.previousPeriod.totalIncome").isEqualTo(50000.0);
        assertThat(r).bodyJson().extractingPath("$.weekly.length()").isEqualTo(6);
        assertThat(r).bodyJson().extractingPath("$.budgets[0].level").isEqualTo("EXCEEDED");
        List<String> highlights = read(r, "$.highlights");
        assertThat(highlights).anyMatch(h -> h.startsWith("You saved 35,000.00"))
                .anyMatch(h -> h.startsWith("Biggest spending: Rent & Housing"))
                .anyMatch(h -> h.startsWith("Spending is up 200.0% compared with October 2026"))
                .anyMatch(h -> h.startsWith("Budget exceeded: Food budget"));
    }

    @Test
    void cacheIsRefreshedWhenAnExpenseIsAdded() {
        String uri = "/api/analysis/summary?from=2026-11-01&to=2026-11-30";
        assertThat(get(token, uri)).bodyJson().extractingPath("$.totalExpenses").isEqualTo(30000.0); // now cached

        createExpense(token, food, "500", "2026-11-20", "Snacks");                                     // evicts

        assertThat(get(token, uri)).bodyJson().extractingPath("$.totalExpenses").isEqualTo(30500.0);
    }

    @Test
    void otherUsersSeeOnlyTheirOwnNumbers() {
        String bob = newUser("bob@example.com");

        MvcTestResult s = get(bob, "/api/analysis/summary?from=2026-11-01&to=2026-11-30");

        assertThat(s).bodyJson().extractingPath("$.totalExpenses").isEqualTo(0.0);
        assertThat(s).bodyJson().extractingPath("$.savingsRatePercent").isNull();   // no income -> no rate
    }

    @Test
    void invalidRangesAreRejected() {
        assertThat(get(token, "/api/analysis/summary?from=2026-12-01&to=2026-11-01")).hasStatus(400);
        assertThat(get(token, "/api/analysis/trend?from=2025-01-01&to=2026-12-31&granularity=DAY")).hasStatus(400);
        assertThat(get(token, "/api/analysis/trend?granularity=HOURLY")).hasStatus(400);
        assertThat(get(token, "/api/analysis/summary?from=2000-01-01&to=2026-12-31")).hasStatus(400);
        assertThat(get(token, "/api/analysis/summary")).hasStatusOk();          // defaults to this month
        assertThat(get(token, "/api/analysis/monthly-report")).hasStatusOk();
    }
}
