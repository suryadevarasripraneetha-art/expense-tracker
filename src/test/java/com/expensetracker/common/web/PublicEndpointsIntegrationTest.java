package com.expensetracker.common.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test: full application context + security filter chain,
 * HTTP calls simulated by MockMvc (no real server port is opened).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PublicEndpointsIntegrationTest {

    @Autowired
    MockMvcTester mvc;

    @Test
    void publicInfoIsReachableWithoutLogin() {
        assertThat(mvc.get().uri("/api/public/info"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.status").isEqualTo("UP");
    }

    @Test
    void healthEndpointIsPublic() {
        assertThat(mvc.get().uri("/actuator/health")).hasStatusOk();
    }

    @Test
    void openApiDocsArePublic() {
        assertThat(mvc.get().uri("/v3/api-docs"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.info.title").isEqualTo("Expense Tracker API");
    }

    @Test
    void everythingElseRequiresLogin() {
        assertThat(mvc.get().uri("/api/expenses")).hasStatus(401);
    }
}
