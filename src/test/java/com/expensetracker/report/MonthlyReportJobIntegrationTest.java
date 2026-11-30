package com.expensetracker.report;

import com.expensetracker.support.IntegrationTestSupport;
import com.expensetracker.support.TestMailbox;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class MonthlyReportJobIntegrationTest extends IntegrationTestSupport {

    private void seedOctober(String token) {
        assertThat(post(token, "/api/incomes", """
                {"amount": 50000, "source": "Salary", "receivedOn": "2026-10-01"}""")).hasStatus(201);
        createExpense(token, categoryId(token, "Rent & Housing"), "15000", "2026-10-05", "Rent");
    }

    @Test
    void jobStoresReportNotifiesAndEmailsOnce() throws Exception {
        String token = newUser("ana@example.com");
        seedOctober(token);
        String admin = adminToken();

        MvcTestResult run = post(admin, "/api/admin/jobs/monthly-reports?month=2026-10", "");
        assertThat(run).hasStatusOk();
        assertThat(run).bodyJson().extractingPath("$.reportsCreated").isEqualTo(1);   // admin has no data: skipped

        TestMailbox.Mail mail = mailbox.awaitMail("ana@example.com", "Your October 2026 summary");
        assertThat(mail.body()).contains("50,000.00", "15,000.00", "Rent &amp; Housing");

        assertThat(get(token, "/api/reports")).bodyJson().extractingPath("$[0].month").isEqualTo("2026-10");
        MvcTestResult saved = get(token, "/api/reports/2026-10");                      // read back from MongoDB
        assertThat(saved).hasStatusOk();
        assertThat(saved).bodyJson().extractingPath("$.summary.totalExpenses").isEqualTo(15000.0);
        assertThat(saved).bodyJson().extractingPath("$.byCategory[0].name").isEqualTo("Rent & Housing");
        await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
            List<String> types = read(get(token, "/api/notifications"), "$.content[*].type");
            assertThat(types).contains("MONTHLY_REPORT");
        });

        // Running again for the same month changes nothing.
        assertThat(post(admin, "/api/admin/jobs/monthly-reports?month=2026-10", ""))
                .bodyJson().extractingPath("$.reportsCreated").isEqualTo(0);
        Thread.sleep(500);
        assertThat(mailbox.to("ana@example.com", "Your October 2026 summary")).hasSize(1);
    }

    @Test
    void optedOutUsersGetTheReportButNoEmail() throws Exception {
        String token = newUser("ana@example.com");
        seedOctober(token);
        put(token, "/api/users/me/preferences", "{\"monthlyReportEmail\": false}");

        post(adminToken(), "/api/admin/jobs/monthly-reports?month=2026-10", "");

        assertThat(get(token, "/api/reports")).bodyJson().extractingPath("$[0].emailed").isEqualTo(false);
        Thread.sleep(500);
        assertThat(mailbox.to("ana@example.com", "summary")).isEmpty();
    }

    @Test
    void usersWithoutDataAreSkippedAndUnknownMonthIs404() {
        String token = newUser("ana@example.com");

        post(adminToken(), "/api/admin/jobs/monthly-reports?month=2026-10", "");

        assertThat(get(token, "/api/reports")).bodyJson().extractingPath("$").asArray().isEmpty();
        assertThat(get(token, "/api/reports/2026-10")).hasStatus(404);
        assertThat(post(token, "/api/admin/jobs/monthly-reports", "")).hasStatus(403);
    }
}
