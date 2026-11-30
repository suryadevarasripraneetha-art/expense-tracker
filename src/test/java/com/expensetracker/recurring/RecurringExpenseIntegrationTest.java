package com.expensetracker.recurring;

import com.expensetracker.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class RecurringExpenseIntegrationTest extends IntegrationTestSupport {

    private final LocalDate today = LocalDate.now();

    private MvcTestResult createRecurring(String token, long categoryId, String frequency, LocalDate start, LocalDate end) {
        return post(token, "/api/recurring-expenses", """
                {"amount": 15000, "categoryId": %d, "description": "Rent", "paymentMethod": "BANK_TRANSFER",
                 "frequency": "%s", "startDate": "%s"%s}"""
                .formatted(categoryId, frequency, start, end == null ? "" : ", \"endDate\": \"" + end + "\""));
    }

    private int expenseCount(String token) {
        return read(get(token, "/api/expenses"), "$.totalElements");
    }

    @Test
    void startingTodayCreatesTheFirstExpenseImmediately() {
        String token = newUser("ana@example.com");
        long rent = categoryId(token, "Rent & Housing");

        MvcTestResult created = createRecurring(token, rent, "MONTHLY", today, null);

        assertThat(created).hasStatus(201);
        assertThat(created).bodyJson().extractingPath("$.occurrencesGenerated").isEqualTo(1);
        assertThat(created).bodyJson().extractingPath("$.nextRunDate").isEqualTo(today.plusMonths(1).toString());
        assertThat(expenseCount(token)).isEqualTo(1);
        assertThat(get(token, "/api/expenses")).bodyJson().extractingPath("$.content[0].spentOn").isEqualTo(today.toString());
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            List<String> types = read(get(token, "/api/notifications"), "$.content[*].type");
            assertThat(types).contains("RECURRING_EXPENSE");
        });
    }

    @Test
    void pastOccurrencesAreNotBackfilled() {
        String token = newUser("ana@example.com");
        long rent = categoryId(token, "Rent & Housing");
        // Started on the 1st, three months ago. (The 1st avoids month-end surprises like 31 Aug -> 30 Nov.)
        LocalDate start = today.withDayOfMonth(1).minusMonths(3);
        boolean dueToday = today.getDayOfMonth() == 1;

        MvcTestResult created = createRecurring(token, rent, "MONTHLY", start, null);

        // Only today's occurrence (if today is the 1st) is created; the three past ones are not.
        LocalDate expectedNext = dueToday ? today.plusMonths(1) : today.withDayOfMonth(1).plusMonths(1);
        assertThat(created).bodyJson().extractingPath("$.nextRunDate").isEqualTo(expectedNext.toString());
        assertThat(expenseCount(token)).isEqualTo(dueToday ? 1 : 0);
    }

    @Test
    void dailyJobCatchesUpOnMissedDaysAndIsIdempotent() {
        String token = newUser("ana@example.com");
        long rent = categoryId(token, "Rent & Housing");
        createRecurring(token, rent, "MONTHLY", today, null);                        // today's created
        String admin = adminToken();
        String inTwoMonths = today.plusMonths(2).toString();

        MvcTestResult run = post(admin, "/api/admin/jobs/recurring-expenses?date=" + inTwoMonths, "");
        assertThat(run).hasStatusOk();
        assertThat(run).bodyJson().extractingPath("$.expensesCreated").isEqualTo(2);  // +1 month and +2 months
        assertThat(expenseCount(token)).isEqualTo(3);

        assertThat(post(admin, "/api/admin/jobs/recurring-expenses?date=" + inTwoMonths, ""))
                .bodyJson().extractingPath("$.expensesCreated").isEqualTo(0);       // nothing new
    }

    @Test
    void endDateStopsTheSeries() {
        String token = newUser("ana@example.com");
        long rent = categoryId(token, "Rent & Housing");

        MvcTestResult created = createRecurring(token, rent, "WEEKLY", today, today.plusDays(6));

        assertThat(created).bodyJson().extractingPath("$.occurrencesGenerated").isEqualTo(1);
        assertThat(created).bodyJson().extractingPath("$.active").isEqualTo(false);  // next week is past the end date
    }

    @Test
    void validationOwnershipAndCategoryProtection() {
        String ana = newUser("ana@example.com");
        String bob = newUser("bob@example.com");
        long pets = id(post(ana, "/api/categories", "{\"name\": \"Pets\"}"));

        assertThat(createRecurring(ana, pets, "MONTHLY", today.plusDays(5), today)).hasStatus(400); // end before start
        assertThat(createRecurring(ana, pets, "DAILY", today, null)).hasStatus(400);
        long id = id(createRecurring(ana, pets, "MONTHLY", today.plusDays(5), null));

        assertThat(get(bob, "/api/recurring-expenses/" + id)).hasStatus(404);
        assertThat(delete(bob, "/api/recurring-expenses/" + id)).hasStatus(404);
        assertThat(delete(ana, "/api/categories/" + pets)).hasStatus(409);           // used by the recurring expense
        assertThat(post(ana, "/api/admin/jobs/recurring-expenses", "")).hasStatus(403);
    }
}
