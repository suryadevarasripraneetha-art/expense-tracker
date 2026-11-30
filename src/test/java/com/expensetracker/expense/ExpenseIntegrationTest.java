package com.expensetracker.expense;

import com.expensetracker.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ExpenseIntegrationTest extends IntegrationTestSupport {

    @Test
    void createAndReadExpense() {
        String token = newUser("ana@example.com");
        long food = categoryId(token, "Food & Dining");

        long id = createExpense(token, food, "450.50", "2026-11-05", "Groceries");

        MvcTestResult read = get(token, "/api/expenses/" + id);
        assertThat(read).hasStatusOk();
        assertThat(read).bodyJson().extractingPath("$.categoryName").isEqualTo("Food & Dining");
        assertThat(read).bodyJson().extractingPath("$.amount").isEqualTo(450.5);
        assertThat(read).bodyJson().extractingPath("$.paymentMethod").isEqualTo("UPI");
    }

    @Test
    void categoryMustBeDefaultOrOwn() {
        String ana = newUser("ana@example.com");
        String bob = newUser("bob@example.com");
        long bobsPets = id(post(bob, "/api/categories", "{\"name\": \"Pets\"}"));

        assertThat(post(ana, "/api/expenses", """
                {"amount": 10, "categoryId": %d, "spentOn": "2026-11-01", "description": "x"}""".formatted(bobsPets)))
                .hasStatus(400);
        assertThat(post(ana, "/api/expenses", """
                {"amount": 10, "categoryId": 999999, "spentOn": "2026-11-01", "description": "x"}"""))
                .hasStatus(400);
    }

    @Test
    void searchCombinesOptionalFilters() {
        String token = newUser("ana@example.com");
        long food = categoryId(token, "Food & Dining");
        long transport = categoryId(token, "Transport");
        createExpense(token, food, "450.00", "2026-11-05", "Groceries at market");
        createExpense(token, food, "1200.00", "2026-11-12", "Dinner with friends");
        createExpense(token, transport, "300.00", "2026-11-12", "Taxi to office");
        createExpense(token, food, "250.00", "2026-10-28", "Pizza_party 50%");

        assertThat(get(token, "/api/expenses")).bodyJson().extractingPath("$.totalElements").isEqualTo(4);
        assertThat(get(token, "/api/expenses?categoryId=" + food)).bodyJson().extractingPath("$.totalElements").isEqualTo(3);
        assertThat(get(token, "/api/expenses?from=2026-11-01&to=2026-11-30")).bodyJson().extractingPath("$.totalElements").isEqualTo(3);
        assertThat(get(token, "/api/expenses?minAmount=300&maxAmount=500")).bodyJson().extractingPath("$.totalElements").isEqualTo(2);
        assertThat(get(token, "/api/expenses?q=DINNER")).bodyJson().extractingPath("$.totalElements").isEqualTo(1);
        // "%" and "_" must match literally, not act as SQL LIKE wildcards. A URI template variable
        // ({q}) is encoded exactly once; writing %25 by hand would be encoded twice by MockMvc.
        assertThat(mvc.get().uri("/api/expenses?q={q}", "50%").header("Authorization", token))
                .bodyJson().extractingPath("$.totalElements").isEqualTo(1);
        // As a wildcard, "ta_i" would match "taxi". Escaped, it only matches the literal text "ta_i".
        assertThat(mvc.get().uri("/api/expenses?q={q}", "ta_i").header("Authorization", token))
                .bodyJson().extractingPath("$.totalElements").isEqualTo(0);
        assertThat(mvc.get().uri("/api/expenses?q={q}", "a_p").header("Authorization", token))
                .bodyJson().extractingPath("$.totalElements").isEqualTo(1);                       // literal "Pizza_party"
        assertThat(get(token, "/api/expenses?categoryId=" + food + "&from=2026-11-01&minAmount=1000"))
                .bodyJson().extractingPath("$.totalElements").isEqualTo(1);
        assertThat(get(token, "/api/expenses?paymentMethod=CASH")).bodyJson().extractingPath("$.totalElements").isEqualTo(0);
    }

    @Test
    void defaultSortIsNewestFirstAndPagingWorks() {
        String token = newUser("ana@example.com");
        long food = categoryId(token, "Food & Dining");
        createExpense(token, food, "10.00", "2026-11-01", "first");
        createExpense(token, food, "20.00", "2026-11-03", "third");
        createExpense(token, food, "30.00", "2026-11-02", "second");

        List<String> newestFirst = read(get(token, "/api/expenses"), "$.content[*].description");
        assertThat(newestFirst).containsExactly("third", "second", "first");

        MvcTestResult page = get(token, "/api/expenses?size=2&page=1&sort=amount,desc");
        assertThat(page).bodyJson().extractingPath("$.totalPages").isEqualTo(2);
        List<String> secondPage = read(page, "$.content[*].description");
        assertThat(secondPage).containsExactly("first");
    }

    @Test
    void updateMovesExpenseToAnotherCategory() {
        String token = newUser("ana@example.com");
        long food = categoryId(token, "Food & Dining");
        long travel = categoryId(token, "Travel");
        long id = createExpense(token, food, "999.00", "2026-11-20", "Train ticket");

        MvcTestResult updated = put(token, "/api/expenses/" + id, """
                {"amount": 999, "categoryId": %d, "spentOn": "2026-11-20", "description": "Train ticket", "paymentMethod": "CARD"}"""
                .formatted(travel));

        assertThat(updated).hasStatusOk();
        assertThat(updated).bodyJson().extractingPath("$.expense.categoryName").isEqualTo("Travel");
        assertThat(updated).bodyJson().extractingPath("$.expense.paymentMethod").isEqualTo("CARD");
        assertThat(updated).bodyJson().extractingPath("$.alerts").asArray().isEmpty();
    }

    @Test
    void usersCannotSeeOrChangeOthersExpenses() {
        String ana = newUser("ana@example.com");
        String bob = newUser("bob@example.com");
        long id = createExpense(ana, categoryId(ana, "Shopping"), "2000.00", "2026-11-10", "Shoes");

        assertThat(get(bob, "/api/expenses/" + id)).hasStatus(404);
        assertThat(put(bob, "/api/expenses/" + id, """
                {"amount": 1, "categoryId": %d, "spentOn": "2026-11-10", "description": "hacked"}"""
                .formatted(categoryId(bob, "Shopping")))).hasStatus(404);
        assertThat(delete(bob, "/api/expenses/" + id)).hasStatus(404);
        assertThat(get(bob, "/api/expenses")).bodyJson().extractingPath("$.totalElements").isEqualTo(0);
    }

    @Test
    void badFiltersGive400() {
        String token = newUser("ana@example.com");

        assertThat(get(token, "/api/expenses?paymentMethod=BITCOIN")).hasStatus(400);
        assertThat(get(token, "/api/expenses?minAmount=500&maxAmount=100")).hasStatus(400);
        assertThat(get(token, "/api/expenses?sort=user.passwordHash")).hasStatus(400);
        assertThat(get(token, "/api/expenses")).hasStatusOk();
        assertThat(mvc.get().uri("/api/expenses").exchange()).hasStatus(401);
    }
}
