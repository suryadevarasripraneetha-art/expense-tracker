package com.expensetracker.savings;

import com.expensetracker.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class SavingsGoalIntegrationTest extends IntegrationTestSupport {

    @Test
    void depositsAndWithdrawalsUpdateProgress() {
        String token = newUser("ana@example.com");
        long id = id(post(token, "/api/savings-goals", """
                {"name": "New laptop", "targetAmount": 80000}"""));

        MvcTestResult afterDeposit = post(token, "/api/savings-goals/" + id + "/contributions", "{\"amount\": 20000}");
        assertThat(afterDeposit).hasStatusOk();
        assertThat(afterDeposit).bodyJson().extractingPath("$.savedAmount").isEqualTo(20000.0);
        assertThat(afterDeposit).bodyJson().extractingPath("$.remaining").isEqualTo(60000.0);
        assertThat(afterDeposit).bodyJson().extractingPath("$.progressPercent").isEqualTo(25.0);
        assertThat(afterDeposit).bodyJson().extractingPath("$.monthlyNeeded").isNull();   // no target date

        MvcTestResult afterWithdraw = post(token, "/api/savings-goals/" + id + "/contributions", "{\"amount\": -5000}");
        assertThat(afterWithdraw).bodyJson().extractingPath("$.savedAmount").isEqualTo(15000.0);

        assertThat(post(token, "/api/savings-goals/" + id + "/contributions", "{\"amount\": -20000}")).hasStatus(400);
        assertThat(post(token, "/api/savings-goals/" + id + "/contributions", "{\"amount\": 0}")).hasStatus(400);

        MvcTestResult done = post(token, "/api/savings-goals/" + id + "/contributions", "{\"amount\": 70000}");
        assertThat(done).bodyJson().extractingPath("$.completed").isEqualTo(true);
        assertThat(done).bodyJson().extractingPath("$.progressPercent").isEqualTo(100.0);  // capped at 100
        assertThat(done).bodyJson().extractingPath("$.remaining").isEqualTo(0.0);
    }

    @Test
    void targetDateGivesMonthlyAmountNeeded() {
        String token = newUser("ana@example.com");
        String targetDate = LocalDate.now().plusDays(300).toString();   // ~10 months away

        MvcTestResult goal = post(token, "/api/savings-goals", """
                {"name": "Emergency fund", "targetAmount": 100000, "targetDate": "%s"}""".formatted(targetDate));

        assertThat(goal).hasStatus(201);
        assertThat(goal).bodyJson().extractingPath("$.monthsLeft").isEqualTo(10);
        assertThat(goal).bodyJson().extractingPath("$.monthlyNeeded").isEqualTo(10000.0);
        assertThat(goal).bodyJson().extractingPath("$.overdue").isEqualTo(false);
    }

    @Test
    void pastTargetDateIsOverdue() {
        String token = newUser("ana@example.com");

        MvcTestResult goal = post(token, "/api/savings-goals", """
                {"name": "Old goal", "targetAmount": 1000, "targetDate": "2020-01-01"}""");

        assertThat(goal).bodyJson().extractingPath("$.overdue").isEqualTo(true);
        assertThat(goal).bodyJson().extractingPath("$.monthlyNeeded").isNull();
    }

    @Test
    void goalsArePrivate() {
        String ana = newUser("ana@example.com");
        String bob = newUser("bob@example.com");
        long id = id(post(ana, "/api/savings-goals", "{\"name\": \"Trip\", \"targetAmount\": 5000}"));

        assertThat(get(bob, "/api/savings-goals/" + id)).hasStatus(404);
        assertThat(post(bob, "/api/savings-goals/" + id + "/contributions", "{\"amount\": 1}")).hasStatus(404);
        assertThat(get(bob, "/api/savings-goals")).bodyJson().extractingPath("$").asArray().isEmpty();
    }
}
