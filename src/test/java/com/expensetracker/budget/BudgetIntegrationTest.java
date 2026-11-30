package com.expensetracker.budget;

import com.expensetracker.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BudgetIntegrationTest extends IntegrationTestSupport {

    private long createBudget(String token, String json) {
        MvcTestResult result = post(token, "/api/budgets", json);
        assertThat(result).hasStatus(201);
        return id(result);
    }

    private MvcTestResult spend(String token, long categoryId, String amount, String date) {
        MvcTestResult result = post(token, "/api/expenses", """
                {"amount": %s, "categoryId": %d, "spentOn": "%s", "description": "test"}"""
                .formatted(amount, categoryId, date));
        assertThat(result).hasStatus(201);
        return result;
    }

    @Test
    void monthlyCategoryBudgetWarnsThenSaysExceeded() {
        String token = newUser("ana@example.com");
        long food = categoryId(token, "Food & Dining");
        createBudget(token, """
                {"name": "Food budget", "amount": 5000, "categoryId": %d, "period": "MONTHLY"}""".formatted(food));

        MvcTestResult ok = spend(token, food, "3000", "2026-11-05");
        assertThat(ok).bodyJson().extractingPath("$.alerts").asArray().isEmpty();

        MvcTestResult warning = spend(token, food, "1100", "2026-11-10");          // 4100 = 82%
        assertThat(warning).bodyJson().extractingPath("$.alerts[0].level").isEqualTo("WARNING");
        assertThat(warning).bodyJson().extractingPath("$.alerts[0].percentUsed").isEqualTo(82.0);
        assertThat(warning).bodyJson().extractingPath("$.alerts[0].message").asString().startsWith("Heads up");

        MvcTestResult exceeded = spend(token, food, "1000", "2026-11-20");         // 5100 = 102%
        assertThat(exceeded).bodyJson().extractingPath("$.alerts[0].level").isEqualTo("EXCEEDED");
        assertThat(exceeded).bodyJson().extractingPath("$.alerts[0].spent").isEqualTo(5100.0);
        assertThat(exceeded).bodyJson().extractingPath("$.alerts[0].message").asString()
                .startsWith("Expenditure exceeded!")
                .contains("5,000.00", "5,100.00", "01 Nov 2026 – 30 Nov 2026");

        // A new month starts from zero again.
        assertThat(spend(token, food, "100", "2026-12-01")).bodyJson().extractingPath("$.alerts").asArray().isEmpty();
    }

    @Test
    void categoryBudgetIgnoresOtherCategoriesButOverallBudgetCountsEverything() {
        String token = newUser("ana@example.com");
        long food = categoryId(token, "Food & Dining");
        long transport = categoryId(token, "Transport");
        createBudget(token, """
                {"name": "Food", "amount": 1000, "categoryId": %d, "period": "MONTHLY"}""".formatted(food));
        createBudget(token, """
                {"name": "Everything", "amount": 2000, "period": "MONTHLY"}""");

        MvcTestResult taxi = spend(token, transport, "2500", "2026-11-03");

        List<String> budgetNames = read(taxi, "$.alerts[*].budgetName");
        assertThat(budgetNames).containsExactly("Everything");
        assertThat(taxi).bodyJson().extractingPath("$.alerts[0].level").isEqualTo("EXCEEDED");
    }

    @Test
    void weeklyBudgetOnlyCountsThatWeek() {
        String token = newUser("ana@example.com");
        long food = categoryId(token, "Food & Dining");
        createBudget(token, """
                {"name": "Weekly food", "amount": 1000, "categoryId": %d, "period": "WEEKLY", "alertThresholdPercent": 90}"""
                .formatted(food));

        spend(token, food, "800", "2026-11-29");                                   // Sunday: previous week
        MvcTestResult monday = spend(token, food, "850", "2026-11-30");            // Monday: new week, 85% < 90%
        assertThat(monday).bodyJson().extractingPath("$.alerts").asArray().isEmpty();

        MvcTestResult status = get(token, "/api/budgets/status?date=2026-12-02");
        assertThat(status).bodyJson().extractingPath("$[0].periodStart").isEqualTo("2026-11-30");
        assertThat(status).bodyJson().extractingPath("$[0].periodEnd").isEqualTo("2026-12-06");
        assertThat(status).bodyJson().extractingPath("$[0].spent").isEqualTo(850.0);
        assertThat(status).bodyJson().extractingPath("$[0].remaining").isEqualTo(150.0);
        assertThat(status).bodyJson().extractingPath("$[0].level").isEqualTo("OK");
    }

    @Test
    void customBudgetOnlyAppliesInsideItsDates() {
        String token = newUser("ana@example.com");
        long travel = categoryId(token, "Travel");
        createBudget(token, """
                {"name": "Holiday", "amount": 10000, "categoryId": %d, "period": "CUSTOM",
                 "startDate": "2026-12-20", "endDate": "2027-01-05"}""".formatted(travel));

        assertThat(spend(token, travel, "12000", "2026-12-10")).bodyJson().extractingPath("$.alerts").asArray().isEmpty();
        MvcTestResult inside = spend(token, travel, "11000", "2026-12-24");
        assertThat(inside).bodyJson().extractingPath("$.alerts[0].level").isEqualTo("EXCEEDED");
        assertThat(inside).bodyJson().extractingPath("$.alerts[0].spent").isEqualTo(11000.0); // the Dec 10 trip isn't counted
    }

    @Test
    void inactiveBudgetsNeverAlert() {
        String token = newUser("ana@example.com");
        long food = categoryId(token, "Food & Dining");
        createBudget(token, """
                {"name": "Paused", "amount": 100, "categoryId": %d, "period": "MONTHLY", "active": false}""".formatted(food));

        assertThat(spend(token, food, "500", "2026-11-05")).bodyJson().extractingPath("$.alerts").asArray().isEmpty();
    }

    @Test
    void updatingAnExpenseReturnsFreshAlerts() {
        String token = newUser("ana@example.com");
        long food = categoryId(token, "Food & Dining");
        createBudget(token, """
                {"name": "Food", "amount": 1000, "categoryId": %d, "period": "MONTHLY"}""".formatted(food));
        long id = expenseIdFrom(spend(token, food, "100", "2026-11-05"));

        MvcTestResult updated = put(token, "/api/expenses/" + id, """
                {"amount": 1500, "categoryId": %d, "spentOn": "2026-11-05", "description": "big shop"}""".formatted(food));

        assertThat(updated).hasStatusOk();
        assertThat(updated).bodyJson().extractingPath("$.alerts[0].level").isEqualTo("EXCEEDED");
    }

    @Test
    void invalidBudgetsAreRejected() {
        String token = newUser("ana@example.com");

        assertThat(post(token, "/api/budgets", """
                {"name": "x", "amount": 100, "period": "CUSTOM"}""")).hasStatus(400);                     // no dates
        assertThat(post(token, "/api/budgets", """
                {"name": "x", "amount": 100, "period": "CUSTOM", "startDate": "2026-12-10", "endDate": "2026-12-01"}"""))
                .hasStatus(400);                                                                           // end before start
        assertThat(post(token, "/api/budgets", """
                {"name": "x", "amount": 100, "period": "MONTHLY", "startDate": "2026-12-01"}""")).hasStatus(400);
        assertThat(post(token, "/api/budgets", """
                {"name": "x", "amount": 100, "period": "MONTHLY", "alertThresholdPercent": 0}""")).hasStatus(400);
        assertThat(post(token, "/api/budgets", """
                {"name": "x", "amount": 100, "period": "YEARLY"}""")).hasStatus(400);
        assertThat(post(token, "/api/budgets", """
                {"name": "x", "amount": 0, "period": "MONTHLY"}""")).hasStatus(400);
    }

    @Test
    void budgetsArePrivateAndProtectTheirCategory() {
        String ana = newUser("ana@example.com");
        String bob = newUser("bob@example.com");
        long pets = id(post(ana, "/api/categories", "{\"name\": \"Pets\"}"));
        long budgetId = createBudget(ana, """
                {"name": "Pets", "amount": 2000, "categoryId": %d, "period": "MONTHLY"}""".formatted(pets));

        assertThat(get(bob, "/api/budgets/" + budgetId)).hasStatus(404);
        assertThat(delete(bob, "/api/budgets/" + budgetId)).hasStatus(404);
        assertThat(get(bob, "/api/budgets")).bodyJson().extractingPath("$").asArray().isEmpty();

        assertThat(delete(ana, "/api/categories/" + pets)).hasStatus(409);   // a budget still uses it
        assertThat(delete(ana, "/api/budgets/" + budgetId)).hasStatus(204);
        assertThat(delete(ana, "/api/categories/" + pets)).hasStatus(204);
    }
}
