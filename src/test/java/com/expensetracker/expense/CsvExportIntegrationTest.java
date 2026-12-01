package com.expensetracker.expense;

import com.expensetracker.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class CsvExportIntegrationTest extends IntegrationTestSupport {

    private String csv(MvcTestResult result) throws Exception {
        return result.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    void exportsMyExpensesAsSafeCsv() throws Exception {
        String token = newUser("ana@example.com");
        long food = categoryId(token, "Food & Dining");
        createExpense(token, food, "450.50", "2026-11-05", "Rice, dal and \\\"ghee\\\"");
        createExpense(token, food, "99", "2026-11-02", "=HYPERLINK(1)");

        MvcTestResult result = get(token, "/api/expenses/export.csv");

        assertThat(result).hasStatusOk().hasContentTypeCompatibleWith(MediaType.parseMediaType("text/csv"));
        assertThat(result.getResponse().getHeader("Content-Disposition")).contains("attachment").contains("expenses.csv");
        String body = csv(result);
        assertThat(body).startsWith("﻿Date,Description,Category,Payment method,Amount\r\n");
        assertThat(body.split("\r\n")).hasSize(3);                                   // header + 2 rows, oldest first
        assertThat(body).contains("2026-11-02,'=HYPERLINK(1),Food & Dining,UPI,99.00\r\n");
        assertThat(body).contains("2026-11-05,\"Rice, dal and \"\"ghee\"\"\",Food & Dining,UPI,450.50\r\n");
    }

    @Test
    void usesTheSameFiltersAsTheList() throws Exception {
        String token = newUser("ana@example.com");
        long food = categoryId(token, "Food & Dining");
        long rent = categoryId(token, "Rent & Housing");
        createExpense(token, food, "100", "2026-10-30", "October food");
        createExpense(token, rent, "15000", "2026-11-01", "Rent");
        createExpense(token, food, "200", "2026-11-03", "November food");

        String body = csv(get(token, "/api/expenses/export.csv?from=2026-11-01&categoryId=" + food));

        assertThat(body).contains("November food").doesNotContain("October food").doesNotContain("Rent,");
    }

    @Test
    void onlyMyOwnExpensesAndOnlyWhenLoggedIn() throws Exception {
        String ana = newUser("ana@example.com");
        String bob = newUser("bob@example.com");
        createExpense(ana, categoryId(ana, "Shopping"), "2000", "2026-11-10", "Ana's shoes");

        assertThat(csv(get(bob, "/api/expenses/export.csv"))).doesNotContain("Ana's shoes");
        assertThat(mvc.get().uri("/api/expenses/export.csv").exchange()).hasStatus(401);
    }
}
