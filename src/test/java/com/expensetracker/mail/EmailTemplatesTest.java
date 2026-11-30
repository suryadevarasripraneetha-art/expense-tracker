package com.expensetracker.mail;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EmailTemplatesTest {

    private final EmailTemplates templates =
            new EmailTemplates(new AppMailProperties("Expense Tracker <no-reply@test>", "http://localhost:8080/"));

    @Test
    void userInputIsEscapedSoItCannotInjectHtml() {
        EmailMessage mail = templates.passwordChanged("x@example.com", "<script>alert(1)</script>");

        assertThat(mail.html()).doesNotContain("<script>").contains("&lt;script&gt;");
        assertThat(mail.text()).contains("<script>alert(1)</script>"); // plain text is never rendered as HTML
    }

    @Test
    void linksUseTheConfiguredBaseUrlWithoutDoubleSlash() {
        EmailMessage mail = templates.verifyEmail("x@example.com", "Ana", "abc123", 24);

        assertThat(mail.text()).contains("http://localhost:8080/verify-email.html?token=abc123");
        assertThat(mail.subject()).isEqualTo("Confirm your email address");
    }
}
