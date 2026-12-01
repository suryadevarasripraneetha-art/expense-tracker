package com.expensetracker.security;

import com.expensetracker.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Rate limiting is off in the test profile (other tests log in a lot); this class switches
 * it on. A different property means Spring starts a separate context for this class.
 */
@TestPropertySource(properties = "app.rate-limit.enabled=true")
class RateLimitIntegrationTest extends IntegrationTestSupport {

    private MvcTestResult loginAttempt() {
        return mvc.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"nobody@example.com\", \"password\": \"Wrong1234\"}").exchange();
    }

    @Test
    void eleventhLoginAttemptInAMinuteIsRejectedWith429() {
        for (int i = 0; i < 10; i++) {
            assertThat(loginAttempt()).hasStatus(401);
        }

        MvcTestResult blocked = loginAttempt();

        assertThat(blocked).hasStatus(429).hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(blocked.getResponse().getHeader("Retry-After")).isNotBlank();
        assertThat(blocked).bodyJson().extractingPath("$.detail").asString().startsWith("Too many attempts");
        // Other endpoints are not affected.
        assertThat(mvc.get().uri("/api/public/info")).hasStatusOk();
    }
}
