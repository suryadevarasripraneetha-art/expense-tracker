package com.expensetracker.audit;

import com.expensetracker.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AuditIntegrationTest extends IntegrationTestSupport {

    @Test
    void myActivityShowsSignupLoginsAndFailedAttempts() {
        String token = newUser("ana@example.com");
        mvc.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"ana@example.com\", \"password\": \"Wrong1234\"}").exchange();

        MvcTestResult activity = get(token, "/api/users/me/activity");

        assertThat(activity).hasStatusOk();
        List<String> actions = read(activity, "$.content[*].action");
        assertThat(actions).contains("SIGNUP", "LOGIN_SUCCESS", "LOGIN_FAILED");
        assertThat(actions.getFirst()).isEqualTo("LOGIN_FAILED");                  // newest first
        assertThat(activity).bodyJson().extractingPath("$.content[0].ipAddress").isEqualTo("127.0.0.1");
    }

    @Test
    void onlyAdminsSeeTheFullAuditLog() {
        String token = newUser("ana@example.com");
        long anaId = ((Number) read(get(token, "/api/users/me"), "$.id")).longValue();

        assertThat(get(token, "/api/admin/audit")).hasStatus(403);

        MvcTestResult forAna = get(adminToken(), "/api/admin/audit?userId=" + anaId);
        assertThat(forAna).hasStatusOk();
        List<String> emails = read(forAna, "$.content[*].email");
        assertThat(emails).isNotEmpty().allMatch(e -> e == null || e.equals("ana@example.com"));
    }

    @Test
    void adminDisablingAnAccountIsAudited() {
        String token = newUser("ana@example.com");
        long anaId = ((Number) read(get(token, "/api/users/me"), "$.id")).longValue();
        String admin = adminToken();

        mvc.patch().uri("/api/admin/users/" + anaId + "/status").header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\": false}").exchange();

        List<String> actions = read(get(admin, "/api/admin/audit?userId=" + anaId), "$.content[*].action");
        assertThat(actions).contains("ACCOUNT_DISABLED");
    }
}
