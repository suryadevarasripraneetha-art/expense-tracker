package com.expensetracker.auth;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockCookie;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End-to-end tests of the whole authentication flow through the real HTTP layer,
 * security filters and the PostgreSQL test database.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthFlowIntegrationTest {

    private static final String PASSWORD = "Secret123";
    private static final String ADMIN_EMAIL = "admin@test.local";   // from application-test.yml
    private static final String ADMIN_PASSWORD = "TestAdmin123";

    @Autowired MockMvcTester mvc;
    @Autowired JdbcTemplate jdbc;

    /**
     * Unlike @DataJpaTest, these tests commit, so clean up before AND after each test
     * (keeping the bootstrap admin), or leftovers break other test classes.
     */
    @BeforeEach
    @AfterEach
    void cleanDatabase() {
        jdbc.update("delete from refresh_tokens");
        jdbc.update("delete from users where email <> ?", ADMIN_EMAIL);
    }

    // ---------------------------------------------------------------- signup

    @Test
    void signupCreatesUserWithNormalizedEmail() {
        MvcTestResult result = signup("Ana@Example.COM", PASSWORD);

        assertThat(result).hasStatus(201);
        assertThat(result).bodyJson().extractingPath("$.email").isEqualTo("ana@example.com");
        assertThat(result).bodyJson().extractingPath("$.role").isEqualTo("USER");
        assertThat(result).bodyText().doesNotContain("password");
    }

    @Test
    void duplicateEmailIsRejected() {
        signup("ana@example.com", PASSWORD);

        assertThat(signup("ANA@example.com", PASSWORD)).hasStatus(409);
    }

    @Test
    void weakPasswordIsRejectedWithFieldError() {
        MvcTestResult result = signup("ana@example.com", "short");

        assertThat(result).hasStatus(400);
        assertThat(result).bodyJson().extractingPath("$.errors.password").isNotNull();
    }

    // ---------------------------------------------------------------- login + profile

    @Test
    void loginReturnsAccessTokenAndSecureRefreshCookie() throws Exception {
        signup("ana@example.com", PASSWORD);

        MvcTestResult login = login("ana@example.com", PASSWORD, false);

        assertThat(login).hasStatusOk();
        assertThat(login).bodyJson().extractingPath("$.tokenType").isEqualTo("Bearer");
        assertThat(login).bodyJson().extractingPath("$.expiresIn").isEqualTo(900);
        MockCookie cookie = refreshCookie(login);
        assertThat(cookie.isHttpOnly()).isTrue();
        assertThat(cookie.getSameSite()).isEqualTo("Strict");
        assertThat(cookie.getPath()).isEqualTo("/api/auth");
        assertThat(cookie.getMaxAge()).isEqualTo(-1); // no "remember me" -> session cookie

        assertThat(mvc.get().uri("/api/users/me").header(HttpHeaders.AUTHORIZATION, bearer(login)))
                .hasStatusOk()
                .bodyJson().extractingPath("$.email").isEqualTo("ana@example.com");
    }

    @Test
    void rememberMeCookieSurvivesBrowserRestartFor30Days() {
        signup("ana@example.com", PASSWORD);

        MockCookie cookie = refreshCookie(login("ana@example.com", PASSWORD, true));

        assertThat(cookie.getMaxAge()).isEqualTo(30 * 24 * 60 * 60);
    }

    @Test
    void wrongPasswordAndUnknownEmailGetTheSameAnswer() {
        signup("ana@example.com", PASSWORD);

        MvcTestResult wrongPassword = login("ana@example.com", "Wrong1234", false);
        MvcTestResult unknownEmail = login("nobody@example.com", PASSWORD, false);

        assertThat(wrongPassword).hasStatus(401);
        assertThat(unknownEmail).hasStatus(401);
        assertThat(wrongPassword).bodyJson().extractingPath("$.detail").isEqualTo("Invalid email or password");
        assertThat(unknownEmail).bodyJson().extractingPath("$.detail").isEqualTo("Invalid email or password");
    }

    @Test
    void missingOrBadTokenGives401ProblemJson() {
        MvcTestResult noToken = mvc.get().uri("/api/users/me").exchange();
        assertThat(noToken).hasStatus(401).hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(noToken).bodyJson().extractingPath("$.detail").isEqualTo("Authentication required");

        MvcTestResult badToken = mvc.get().uri("/api/users/me").header(HttpHeaders.AUTHORIZATION, "Bearer not.a.jwt").exchange();
        assertThat(badToken).hasStatus(401);
        assertThat(badToken).bodyJson().extractingPath("$.detail").isEqualTo("Access token is invalid or expired");
    }

    // ---------------------------------------------------------------- refresh + logout

    @Test
    void refreshRotatesTokenAndReuseRevokesEverything() throws InterruptedException {
        signup("ana@example.com", PASSWORD);
        Cookie first = refreshCookie(login("ana@example.com", PASSWORD, true));

        MvcTestResult refreshed = refresh(first);
        assertThat(refreshed).hasStatusOk();
        assertThat(refreshed).bodyJson().extractingPath("$.accessToken").isNotNull();
        Cookie second = refreshCookie(refreshed);
        assertThat(second.getValue()).isNotEqualTo(first.getValue());

        Thread.sleep(1200); // past the reuse grace period (1 s in the test profile)

        // The old token was replaced long ago; using it again looks like theft -> everything revoked.
        assertThat(refresh(first)).hasStatus(401);
        assertThat(refresh(second)).hasStatus(401);
    }

    @Test
    void parallelRefreshWithinGracePeriodIsNotTreatedAsTheft() {
        signup("ana@example.com", PASSWORD);
        Cookie original = refreshCookie(login("ana@example.com", PASSWORD, true));

        // Two tabs refresh with the same cookie a moment apart: both get a fresh token.
        MvcTestResult tabA = refresh(original);
        MvcTestResult tabB = refresh(original);

        assertThat(tabA).hasStatusOk();
        assertThat(tabB).hasStatusOk();
        assertThat(refreshCookie(tabB).getValue()).isNotEqualTo(refreshCookie(tabA).getValue());
        assertThat(refresh(refreshCookie(tabA))).hasStatusOk();   // nobody was logged out
    }

    @Test
    void loggedOutTokenGetsNoGracePeriod() {
        signup("ana@example.com", PASSWORD);
        Cookie cookie = refreshCookie(login("ana@example.com", PASSWORD, false));

        mvc.post().uri("/api/auth/logout").cookie(cookie).exchange();

        assertThat(refresh(cookie)).hasStatus(401);
    }

    @Test
    void logoutClearsCookieAndRevokesRefreshToken() {
        signup("ana@example.com", PASSWORD);
        Cookie cookie = refreshCookie(login("ana@example.com", PASSWORD, false));

        MvcTestResult logout = mvc.post().uri("/api/auth/logout").cookie(cookie).exchange();

        assertThat(logout).hasStatus(204);
        assertThat(refreshCookie(logout).getMaxAge()).isZero(); // browser deletes it
        assertThat(refresh(cookie)).hasStatus(401);
    }

    // ---------------------------------------------------------------- lockout

    @Test
    void accountLocksAfterFiveWrongPasswords() {
        signup("ana@example.com", PASSWORD);

        for (int i = 0; i < 5; i++) {
            assertThat(login("ana@example.com", "Wrong1234", false)).hasStatus(401);
        }

        // Even the correct password is refused while locked.
        assertThat(login("ana@example.com", PASSWORD, false)).hasStatus(423);
    }

    // ---------------------------------------------------------------- roles

    @Test
    void userGets403OnAdminEndpointsAdminGets200() {
        signup("ana@example.com", PASSWORD);
        String userToken = bearer(login("ana@example.com", PASSWORD, false));
        String adminToken = bearer(login(ADMIN_EMAIL, ADMIN_PASSWORD, false));

        MvcTestResult asUser = mvc.get().uri("/api/admin/users").header(HttpHeaders.AUTHORIZATION, userToken).exchange();
        assertThat(asUser).hasStatus(403).hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON);

        MvcTestResult asAdmin = mvc.get().uri("/api/admin/users").header(HttpHeaders.AUTHORIZATION, adminToken).exchange();
        assertThat(asAdmin).hasStatusOk();
        assertThat(asAdmin).bodyJson().extractingPath("$.totalElements").isEqualTo(2);
    }

    @Test
    void disabledUserIsLoggedOutAndCannotLogIn() throws Exception {
        String userId = JsonPath.read(signup("ana@example.com", PASSWORD).getResponse().getContentAsString(), "$.id").toString();
        Cookie userCookie = refreshCookie(login("ana@example.com", PASSWORD, true));
        String adminToken = bearer(login(ADMIN_EMAIL, ADMIN_PASSWORD, false));

        assertThat(mvc.patch().uri("/api/admin/users/" + userId + "/status")
                .header(HttpHeaders.AUTHORIZATION, adminToken)
                .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\": false}"))
                .hasStatusOk()
                .bodyJson().extractingPath("$.enabled").isEqualTo(false);

        assertThat(refresh(userCookie)).hasStatus(401);                           // sessions revoked
        assertThat(login("ana@example.com", PASSWORD, false)).hasStatus(403);     // can't log in
    }

    // ---------------------------------------------------------------- profile

    @Test
    void changePasswordRequiresCurrentPasswordAndLogsOutOtherDevices() {
        signup("ana@example.com", PASSWORD);
        MvcTestResult login = login("ana@example.com", PASSWORD, true);

        assertThat(changePassword(login, "Wrong1234", "NewSecret456")).hasStatus(400);
        assertThat(changePassword(login, PASSWORD, "NewSecret456")).hasStatus(204);

        assertThat(refresh(refreshCookie(login))).hasStatus(401);
        assertThat(login("ana@example.com", PASSWORD, false)).hasStatus(401);
        assertThat(login("ana@example.com", "NewSecret456", false)).hasStatusOk();
    }

    @Test
    void updateProfileChangesName() {
        signup("ana@example.com", PASSWORD);
        String token = bearer(login("ana@example.com", PASSWORD, false));

        assertThat(mvc.put().uri("/api/users/me").header(HttpHeaders.AUTHORIZATION, token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"fullName\": \"Ana Maria\"}"))
                .hasStatusOk()
                .bodyJson().extractingPath("$.fullName").isEqualTo("Ana Maria");
    }

    // ---------------------------------------------------------------- helpers

    private MvcTestResult signup(String email, String password) {
        return mvc.post().uri("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"fullName": "Ana Silva", "email": "%s", "password": "%s"}
                        """.formatted(email, password))
                .exchange();
    }

    private MvcTestResult login(String email, String password, boolean rememberMe) {
        return mvc.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s", "rememberMe": %s}
                        """.formatted(email, password, rememberMe))
                .exchange();
    }

    private MvcTestResult refresh(Cookie cookie) {
        return mvc.post().uri("/api/auth/refresh").cookie(cookie).exchange();
    }

    private MvcTestResult changePassword(MvcTestResult login, String current, String next) {
        return mvc.put().uri("/api/users/me/password").header(HttpHeaders.AUTHORIZATION, bearer(login))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"currentPassword": "%s", "newPassword": "%s"}
                        """.formatted(current, next))
                .exchange();
    }

    private static String bearer(MvcTestResult login) {
        try {
            String token = JsonPath.read(login.getResponse().getContentAsString(), "$.accessToken");
            return "Bearer " + token;
        } catch (Exception e) {
            throw new IllegalStateException("Login response had no access token", e);
        }
    }

    private static MockCookie refreshCookie(MvcTestResult result) {
        Cookie cookie = result.getResponse().getCookie("refresh_token");
        assertThat(cookie).as("refresh_token cookie").isNotNull();
        return (MockCookie) cookie;
    }
}
