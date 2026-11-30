package com.expensetracker.auth;

import com.expensetracker.support.IntegrationTestSupport;
import com.expensetracker.support.TestMailbox;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** Email verification and forgot/reset password, end to end (emails captured by TestMailbox). */
class AccountEmailIntegrationTest extends IntegrationTestSupport {

    private MvcTestResult postPublic(String uri, String json) {
        return mvc.post().uri(uri).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    // ---------------------------------------------------------------- verification

    @Test
    void signupSendsVerificationEmailAndLinkVerifiesOnce() {
        String token = newUser("ana@example.com");
        assertThat(get(token, "/api/users/me")).bodyJson().extractingPath("$.emailVerified").isEqualTo(false);

        TestMailbox.Mail mail = mailbox.awaitMail("ana@example.com", "Confirm your email");
        assertThat(mail.body()).contains("/verify-email.html?token=");
        String link = TestMailbox.tokenFrom(mail);

        assertThat(postPublic("/api/auth/verify-email", "{\"token\": \"" + link + "\"}")).hasStatus(204);
        assertThat(get(token, "/api/users/me")).bodyJson().extractingPath("$.emailVerified").isEqualTo(true);
        assertThat(postPublic("/api/auth/verify-email", "{\"token\": \"" + link + "\"}")).hasStatus(400); // single use
    }

    @Test
    void resendInvalidatesTheOldLink() {
        String token = newUser("ana@example.com");
        String first = TestMailbox.tokenFrom(mailbox.awaitMail("ana@example.com", "Confirm your email"));

        assertThat(post(token, "/api/auth/resend-verification", "")).hasStatus(202);
        await().atMost(Duration.ofSeconds(10)).until(() -> mailbox.to("ana@example.com", "Confirm your email").size() == 2);
        String second = TestMailbox.tokenFrom(mailbox.to("ana@example.com", "Confirm your email").getLast());

        assertThat(postPublic("/api/auth/verify-email", "{\"token\": \"" + first + "\"}")).hasStatus(400);
        assertThat(postPublic("/api/auth/verify-email", "{\"token\": \"" + second + "\"}")).hasStatus(204);
        assertThat(post(token, "/api/auth/resend-verification", "")).hasStatus(400); // already verified
    }

    @Test
    void garbageTokenIsRejected() {
        assertThat(postPublic("/api/auth/verify-email", "{\"token\": \"not-a-real-token\"}")).hasStatus(400);
    }

    // ---------------------------------------------------------------- password reset

    @Test
    void forgotPasswordAnswersTheSameForUnknownEmails() throws Exception {
        newUser("ana@example.com");

        MvcTestResult known = postPublic("/api/auth/forgot-password", "{\"email\": \"ana@example.com\"}");
        MvcTestResult unknown = postPublic("/api/auth/forgot-password", "{\"email\": \"nobody@example.com\"}");

        assertThat(known).hasStatus(202);
        assertThat(unknown).hasStatus(202);
        assertThat(unknown.getResponse().getContentAsString()).isEqualTo(known.getResponse().getContentAsString());
        mailbox.awaitMail("ana@example.com", "Reset your password");
        assertThat(mailbox.to("nobody@example.com", "")).isEmpty();
    }

    @Test
    void resetPasswordChangesItUnlocksAndNotifies() {
        newUser("ana@example.com");
        for (int i = 0; i < 5; i++) {                                             // lock the account
            postPublic("/api/auth/login", "{\"email\": \"ana@example.com\", \"password\": \"Wrong1234\"}");
        }
        assertThat(postPublic("/api/auth/login", "{\"email\": \"ana@example.com\", \"password\": \"Secret123\"}")).hasStatus(423);

        postPublic("/api/auth/forgot-password", "{\"email\": \"ana@example.com\"}");
        String resetToken = TestMailbox.tokenFrom(mailbox.awaitMail("ana@example.com", "Reset your password"));

        assertThat(postPublic("/api/auth/reset-password", """
                {"token": "%s", "newPassword": "weak"}""".formatted(resetToken))).hasStatus(400);
        assertThat(postPublic("/api/auth/reset-password", """
                {"token": "%s", "newPassword": "BrandNew2026"}""".formatted(resetToken))).hasStatus(204);
        assertThat(postPublic("/api/auth/reset-password", """
                {"token": "%s", "newPassword": "Another2026"}""".formatted(resetToken))).hasStatus(400); // used up

        assertThat(postPublic("/api/auth/login", "{\"email\": \"ana@example.com\", \"password\": \"Secret123\"}")).hasStatus(401);
        String token = login("ana@example.com", "BrandNew2026");                 // unlocked + new password

        mailbox.awaitMail("ana@example.com", "Your password was changed");
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            List<String> types = read(get(token, "/api/notifications"), "$.content[*].type");
            assertThat(types).contains("SECURITY");
        });
    }

    @Test
    void changingPasswordInSettingsSendsSecurityEmail() {
        String token = newUser("ana@example.com");

        assertThat(put(token, "/api/users/me/password", """
                {"currentPassword": "Secret123", "newPassword": "Changed2026"}""")).hasStatus(204);

        mailbox.awaitMail("ana@example.com", "Your password was changed");
    }

    @Test
    void preferencesCanTurnOffTheMonthlyEmail() {
        String token = newUser("ana@example.com");

        MvcTestResult result = put(token, "/api/users/me/preferences", "{\"monthlyReportEmail\": false}");

        assertThat(result).hasStatusOk();
        assertThat(result).bodyJson().extractingPath("$.monthlyReportEmail").isEqualTo(false);
    }
}
