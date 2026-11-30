package com.expensetracker.category;

import com.expensetracker.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CategoryIntegrationTest extends IntegrationTestSupport {

    @Test
    void everyUserSeesTheTenDefaultCategories() {
        String token = newUser("ana@example.com");

        MvcTestResult list = get(token, "/api/categories");

        assertThat(list).hasStatusOk();
        List<String> names = read(list, "$[*].name");
        assertThat(names).hasSize(10).contains("Food & Dining", "Rent & Housing", "Other");
        List<Boolean> defaults = read(list, "$[*].isDefault");
        assertThat(defaults).containsOnly(true);
    }

    @Test
    void createOwnCategoryAndRejectDuplicates() {
        String token = newUser("ana@example.com");

        MvcTestResult created = post(token, "/api/categories", """
                {"name": "Pets", "color": "#2A9D8F"}""");
        assertThat(created).hasStatus(201);
        assertThat(created).bodyJson().extractingPath("$.color").isEqualTo("#2a9d8f");
        assertThat(created).bodyJson().extractingPath("$.isDefault").isEqualTo(false);

        assertThat(post(token, "/api/categories", "{\"name\": \"pets\"}")).hasStatus(409);          // same name, other case
        assertThat(post(token, "/api/categories", "{\"name\": \"Transport\"}")).hasStatus(409);     // clashes with a default
        assertThat(post(token, "/api/categories", "{\"name\": \"Gym\", \"color\": \"red\"}")).hasStatus(400);
        assertThat(read(get(token, "/api/categories"), "$.length()").toString()).isEqualTo("11");
    }

    @Test
    void customCategoriesArePrivate() {
        String ana = newUser("ana@example.com");
        String bob = newUser("bob@example.com");
        long petsId = id(post(ana, "/api/categories", "{\"name\": \"Pets\"}"));

        List<String> bobsNames = read(get(bob, "/api/categories"), "$[*].name");
        assertThat(bobsNames).doesNotContain("Pets");
        assertThat(put(bob, "/api/categories/" + petsId, "{\"name\": \"Mine now\"}")).hasStatus(404);
        assertThat(delete(bob, "/api/categories/" + petsId)).hasStatus(404);
    }

    @Test
    void defaultCategoriesAreReadOnly() {
        String token = newUser("ana@example.com");
        long food = categoryId(token, "Food & Dining");

        assertThat(put(token, "/api/categories/" + food, "{\"name\": \"Snacks\"}")).hasStatus(403);
        assertThat(delete(token, "/api/categories/" + food)).hasStatus(403);
    }

    @Test
    void categoryInUseCannotBeDeleted() {
        String token = newUser("ana@example.com");
        long petsId = id(post(token, "/api/categories", "{\"name\": \"Pets\"}"));
        long expenseId = createExpense(token, petsId, "800.00", "2026-11-03", "Vet visit");

        MvcTestResult refused = delete(token, "/api/categories/" + petsId);
        assertThat(refused).hasStatus(409);
        assertThat(refused).bodyJson().extractingPath("$.detail").asString().contains("1 expense");

        assertThat(delete(token, "/api/expenses/" + expenseId)).hasStatus(204);
        assertThat(delete(token, "/api/categories/" + petsId)).hasStatus(204);
    }
}
