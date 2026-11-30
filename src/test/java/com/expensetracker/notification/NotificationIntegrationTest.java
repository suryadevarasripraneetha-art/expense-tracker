package com.expensetracker.notification;

import com.expensetracker.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

class NotificationIntegrationTest extends IntegrationTestSupport {

    private List<String> types(String token) {
        return read(get(token, "/api/notifications"), "$.content[*].type");
    }

    @Test
    void budgetAlertsBecomeNotificationsAndOneExceededEmail() throws Exception {
        String token = newUser("ana@example.com");
        long food = categoryId(token, "Food & Dining");
        assertThat(post(token, "/api/budgets", """
                {"name": "Food budget", "amount": 1000, "categoryId": %d, "period": "MONTHLY"}""".formatted(food))).hasStatus(201);

        createExpense(token, food, "850", "2026-11-05", "groceries");            // WARNING
        createExpense(token, food, "300", "2026-11-10", "dinner");               // EXCEEDED
        await().atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> assertThat(types(token)).contains("BUDGET_WARNING", "BUDGET_EXCEEDED"));
        mailbox.awaitMail("ana@example.com", "Budget exceeded: Food budget");

        createExpense(token, food, "200", "2026-11-12", "lunch");                // still exceeded: no repeat
        Thread.sleep(1000);                                                      // give the async listener time
        assertThat(types(token).stream().filter(t -> t.startsWith("BUDGET"))).hasSize(2);
        assertThat(mailbox.to("ana@example.com", "Budget exceeded")).hasSize(1);
    }

    @Test
    void readUnreadAndDelete() {
        String token = newUser("ana@example.com");
        long food = categoryId(token, "Food & Dining");
        post(token, "/api/budgets", """
                {"name": "Tiny", "amount": 10, "categoryId": %d, "period": "MONTHLY"}""".formatted(food));
        createExpense(token, food, "50", "2026-11-05", "x");
        await().atMost(Duration.ofSeconds(10)).until(() -> !types(token).isEmpty());

        assertThat(get(token, "/api/notifications/unread-count")).bodyJson().extractingPath("$.count").isEqualTo(1);
        String id = read(get(token, "/api/notifications"), "$.content[0].id");

        assertThat(post(token, "/api/notifications/" + id + "/read", "")).hasStatus(204);
        assertThat(get(token, "/api/notifications/unread-count")).bodyJson().extractingPath("$.count").isEqualTo(0);
        assertThat(get(token, "/api/notifications?unreadOnly=true")).bodyJson().extractingPath("$.totalElements").isEqualTo(0);
        assertThat(post(token, "/api/notifications/read-all", "")).bodyJson().extractingPath("$.updated").isEqualTo(0);

        assertThat(delete(token, "/api/notifications/" + id)).hasStatus(204);
        assertThat(get(token, "/api/notifications")).bodyJson().extractingPath("$.totalElements").isEqualTo(0);
    }

    @Test
    void notificationsArePrivate() {
        String ana = newUser("ana@example.com");
        String bob = newUser("bob@example.com");
        long food = categoryId(ana, "Food & Dining");
        post(ana, "/api/budgets", """
                {"name": "Tiny", "amount": 10, "categoryId": %d, "period": "MONTHLY"}""".formatted(food));
        createExpense(ana, food, "50", "2026-11-05", "x");
        await().atMost(Duration.ofSeconds(10)).until(() -> !types(ana).isEmpty());
        String anasId = read(get(ana, "/api/notifications"), "$.content[0].id");

        MvcTestResult bobsList = get(bob, "/api/notifications");
        assertThat(bobsList).bodyJson().extractingPath("$.totalElements").isEqualTo(0);
        assertThat(post(bob, "/api/notifications/" + anasId + "/read", "")).hasStatus(404);
        assertThat(delete(bob, "/api/notifications/" + anasId)).hasStatus(404);
    }
}
