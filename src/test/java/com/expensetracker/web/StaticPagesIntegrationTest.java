package com.expensetracker.web;

import com.expensetracker.support.IntegrationTestSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;

/** The website files are public; the data behind them is not. Security headers are present. */
class StaticPagesIntegrationTest extends IntegrationTestSupport {

    @ParameterizedTest
    @ValueSource(strings = {"/login.html", "/signup.html", "/dashboard.html", "/expenses.html", "/budgets.html",
            "/analysis.html", "/settings.html", "/admin.html", "/verify-email.html", "/reset-password.html"})
    void pagesArePublicHtmlWithASecurityPolicy(String page) {
        MvcTestResult result = mvc.get().uri(page).exchange();

        assertThat(result).hasStatusOk().hasContentTypeCompatibleWith(MediaType.TEXT_HTML);
        assertThat(result.getResponse().getHeader("Content-Security-Policy"))
                .contains("default-src 'self'", "script-src 'self' https://cdn.jsdelivr.net", "frame-ancestors 'none'")
                .doesNotContain("unsafe-inline");
        assertThat(result.getResponse().getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
    }

    @Test
    void scriptsAndStylesArePublic() {
        assertThat(mvc.get().uri("/js/api.js")).hasStatusOk();
        assertThat(mvc.get().uri("/js/pages/dashboard.js")).hasStatusOk();
        assertThat(mvc.get().uri("/css/app.css")).hasStatusOk();
    }

    @Test
    void pagesContainNoInlineScripts() throws Exception {
        String html = mvc.get().uri("/dashboard.html").exchange().getResponse().getContentAsString();
        // Every <script> must load a file (src=...); inline code would be blocked by the CSP.
        assertThat(html.split("<script").length - 1).isEqualTo(2);
        assertThat(html).doesNotContain("<script>").doesNotContain("onclick=").doesNotContain("style=\"");
    }

    @Test
    void swaggerUiKeepsWorkingWithoutOurPolicy() {
        MvcTestResult swagger = mvc.get().uri("/swagger-ui/index.html").exchange();
        assertThat(swagger).hasStatusOk();
        assertThat(swagger.getResponse().getHeader("Content-Security-Policy")).isNull();
    }

    @Test
    void theDataStillNeedsALogin() {
        assertThat(mvc.get().uri("/api/expenses")).hasStatus(401);
        assertThat(mvc.get().uri("/api/users/me")).hasStatus(401);
    }
}
