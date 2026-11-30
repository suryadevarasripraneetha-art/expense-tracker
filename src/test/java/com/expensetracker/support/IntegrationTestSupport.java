package com.expensetracker.support;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.cache.CacheManager;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Base class for end-to-end tests: full app + security + PostgreSQL test DB.
 * All subclasses share one cached Spring context (same configuration), so only
 * the first test class pays the startup cost.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestMailConfig.class)
public abstract class IntegrationTestSupport {

    protected static final String PASSWORD = "Secret123";
    protected static final String ADMIN_EMAIL = "admin@test.local";     // from application-test.yml
    protected static final String ADMIN_PASSWORD = "TestAdmin123";

    @Autowired protected MockMvcTester mvc;
    @Autowired protected JdbcTemplate jdbc;
    @Autowired protected CacheManager cacheManager;
    @Autowired protected MongoTemplate mongo;
    @Autowired protected TestMailbox mailbox;

    /**
     * Deleting users cascades (ON DELETE CASCADE) to their tokens, categories, incomes, expenses...
     * Caches are cleared too: a raw SQL delete bypasses the services' @CacheEvict.
     * MongoDB collections and the fake mailbox are emptied as well.
     */
    @BeforeEach
    @AfterEach
    void cleanDatabase() {
        jdbc.update("delete from users where email <> 'admin@test.local'");
        cacheManager.getCacheNames().forEach(name -> cacheManager.getCache(name).clear());
        for (String collection : List.of("notifications", "audit_events", "monthly_reports")) {
            mongo.remove(new Query(), collection);
        }
        mailbox.clear();
    }

    protected String adminToken() {
        return login(ADMIN_EMAIL, ADMIN_PASSWORD);
    }

    protected String login(String email, String password) {
        MvcTestResult login = mvc.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s", "rememberMe": false}
                        """.formatted(email, password))
                .exchange();
        assertThat(login).hasStatusOk();
        return "Bearer " + read(login, "$.accessToken");
    }

    /** Signs up + logs in, returns the "Bearer ..." header value. */
    protected String newUser(String email) {
        assertThat(mvc.post().uri("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"fullName": "Test User", "email": "%s", "password": "%s"}
                        """.formatted(email, PASSWORD)))
                .hasStatus(201);
        MvcTestResult login = mvc.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s", "rememberMe": false}
                        """.formatted(email, PASSWORD))
                .exchange();
        assertThat(login).hasStatusOk();
        return "Bearer " + read(login, "$.accessToken");
    }

    protected MvcTestResult get(String token, String uri) {
        return mvc.get().uri(uri).header(HttpHeaders.AUTHORIZATION, token).exchange();
    }

    protected MvcTestResult post(String token, String uri, String json) {
        return mvc.post().uri(uri).header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    protected MvcTestResult put(String token, String uri, String json) {
        return mvc.put().uri(uri).header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    protected MvcTestResult delete(String token, String uri) {
        return mvc.delete().uri(uri).header(HttpHeaders.AUTHORIZATION, token).exchange();
    }

    @SuppressWarnings("unchecked")
    protected static <T> T read(MvcTestResult result, String jsonPath) {
        try {
            return (T) JsonPath.read(result.getResponse().getContentAsString(), jsonPath);
        } catch (Exception e) {
            throw new IllegalStateException("Can't read " + jsonPath, e);
        }
    }

    protected static long id(MvcTestResult created) {
        return ((Number) read(created, "$.id")).longValue();
    }

    /** Id of a default category by name, e.g. "Food & Dining". */
    protected long categoryId(String token, String name) {
        List<Number> ids = read(get(token, "/api/categories"), "$[?(@.name == '" + name + "')].id");
        assertThat(ids).as("category " + name).hasSize(1);
        return ids.getFirst().longValue();
    }

    protected long createExpense(String token, long categoryId, String amount, String date, String description) {
        MvcTestResult result = post(token, "/api/expenses", """
                {"amount": %s, "categoryId": %d, "spentOn": "%s", "description": "%s", "paymentMethod": "UPI"}
                """.formatted(amount, categoryId, date, description));
        assertThat(result).hasStatus(201);
        return expenseIdFrom(result);
    }

    /** The create response is {"expense": {...}, "alerts": [...]}. */
    protected long expenseIdFrom(MvcTestResult created) {
        return ((Number) read(created, "$.expense.id")).longValue();
    }
}
