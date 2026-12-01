package com.expensetracker.admin;

import com.expensetracker.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class AdminStatsIntegrationTest extends IntegrationTestSupport {

    @Test
    void adminSeesAppWideCountsUsersDoNot() {
        String ana = newUser("ana@example.com");
        newUser("bob@example.com");
        String today = LocalDate.now().toString();
        createExpense(ana, categoryId(ana, "Food & Dining"), "450", today, "groceries");
        createExpense(ana, categoryId(ana, "Transport"), "50", today, "bus");

        assertThat(get(ana, "/api/admin/stats")).hasStatus(403);

        MvcTestResult stats = get(adminToken(), "/api/admin/stats");
        assertThat(stats).hasStatusOk();
        assertThat(stats).bodyJson().extractingPath("$.totalUsers").isEqualTo(3);          // admin + ana + bob
        assertThat(stats).bodyJson().extractingPath("$.enabledUsers").isEqualTo(3);
        assertThat(stats).bodyJson().extractingPath("$.verifiedUsers").isEqualTo(1);       // only the admin
        // ana + bob, plus the test admin if it was created within the last 30 days.
        assertThat(((Number) read(stats, "$.newUsersLast30Days")).intValue()).isBetween(2, 3);
        assertThat(stats).bodyJson().extractingPath("$.totalExpenses").isEqualTo(2);
        assertThat(stats).bodyJson().extractingPath("$.expensesThisMonthTotal").isEqualTo(500.0);
    }
}
