package com.expensetracker.income;

import com.expensetracker.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class IncomeIntegrationTest extends IntegrationTestSupport {

    private long addIncome(String token, String amount, String source, String date) {
        MvcTestResult result = post(token, "/api/incomes", """
                {"amount": %s, "source": "%s", "receivedOn": "%s"}""".formatted(amount, source, date));
        assertThat(result).hasStatus(201);
        return id(result);
    }

    @Test
    void createReadUpdateDelete() {
        String token = newUser("ana@example.com");

        MvcTestResult created = post(token, "/api/incomes", """
                {"amount": 60000, "source": " Salary ", "receivedOn": "2026-11-01", "note": "November"}""");
        assertThat(created).hasStatus(201);
        assertThat(created).bodyJson().extractingPath("$.source").isEqualTo("Salary");
        long id = id(created);

        assertThat(get(token, "/api/incomes/" + id)).bodyJson().extractingPath("$.amount").isEqualTo(60000.0);

        MvcTestResult updated = put(token, "/api/incomes/" + id, """
                {"amount": 62500.50, "source": "Salary", "receivedOn": "2026-11-01"}""");
        assertThat(updated).hasStatusOk();
        assertThat(updated).bodyJson().extractingPath("$.amount").isEqualTo(62500.5);
        assertThat(updated).bodyJson().extractingPath("$.note").isNull();

        assertThat(delete(token, "/api/incomes/" + id)).hasStatus(204);
        assertThat(get(token, "/api/incomes/" + id)).hasStatus(404);
    }

    @Test
    void listFiltersByDateAndSortsNewestFirst() {
        String token = newUser("ana@example.com");
        addIncome(token, "60000", "Salary", "2026-10-01");
        addIncome(token, "60000", "Salary", "2026-11-01");
        addIncome(token, "5000", "Freelance", "2026-11-15");

        MvcTestResult november = get(token, "/api/incomes?from=2026-11-01&to=2026-11-30");
        assertThat(november).hasStatusOk();
        assertThat(november).bodyJson().extractingPath("$.totalElements").isEqualTo(2);
        List<String> dates = read(november, "$.content[*].receivedOn");
        assertThat(dates).containsExactly("2026-11-15", "2026-11-01");

        List<String> byAmount = read(get(token, "/api/incomes?sort=amount,asc"), "$.content[*].source");
        assertThat(byAmount.getFirst()).isEqualTo("Freelance");

        MvcTestResult firstPage = get(token, "/api/incomes?size=2&page=0");
        assertThat(firstPage).bodyJson().extractingPath("$.totalPages").isEqualTo(2);
    }

    @Test
    void invalidInputIsRejected() {
        String token = newUser("ana@example.com");

        assertThat(post(token, "/api/incomes", """
                {"amount": -5, "source": "Salary", "receivedOn": "2026-11-01"}""")).hasStatus(400);
        assertThat(post(token, "/api/incomes", """
                {"amount": 10.555, "source": "Salary", "receivedOn": "2026-11-01"}""")).hasStatus(400);
        assertThat(post(token, "/api/incomes", """
                {"amount": 10, "source": "", "receivedOn": "2026-11-01"}""")).hasStatus(400);
        assertThat(get(token, "/api/incomes?from=2026-12-01&to=2026-11-01")).hasStatus(400);
        assertThat(get(token, "/api/incomes?sort=passwordHash")).hasStatus(400);
        assertThat(get(token, "/api/incomes?from=01/11/2026")).hasStatus(400);
    }

    @Test
    void usersCannotTouchEachOthersIncome() {
        String ana = newUser("ana@example.com");
        String bob = newUser("bob@example.com");
        long anasIncome = addIncome(ana, "60000", "Salary", "2026-11-01");

        assertThat(get(bob, "/api/incomes/" + anasIncome)).hasStatus(404);
        assertThat(delete(bob, "/api/incomes/" + anasIncome)).hasStatus(404);
        assertThat(get(bob, "/api/incomes")).bodyJson().extractingPath("$.totalElements").isEqualTo(0);
    }
}
