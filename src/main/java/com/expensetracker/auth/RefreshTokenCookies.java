package com.expensetracker.auth;

import com.expensetracker.security.SecurityProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

/**
 * Builds the refresh-token cookie.
 * <ul>
 *   <li><b>HttpOnly</b>: JavaScript can't read it, so an XSS bug can't steal it.</li>
 *   <li><b>Secure</b>: only sent over HTTPS (off for http://localhost in dev).</li>
 *   <li><b>SameSite=Strict</b>: never sent from other websites, which blocks CSRF.</li>
 *   <li><b>Path=/api/auth</b>: only sent to the auth endpoints, not to every request.</li>
 *   <li><b>Max-Age</b>: set for "remember me" (survives a browser restart); omitted
 *       otherwise, which makes it a session cookie deleted when the browser closes.</li>
 * </ul>
 */
@Component
public class RefreshTokenCookies {

    static final String COOKIE_PATH = "/api/auth";

    private final String name;
    private final boolean secure;

    public RefreshTokenCookies(SecurityProperties properties) {
        this.name = properties.refreshToken().cookieName();
        this.secure = properties.refreshToken().cookieSecure();
    }

    public ResponseCookie create(RefreshTokenService.IssuedToken token) {
        ResponseCookie.ResponseCookieBuilder cookie = base(token.rawValue());
        if (token.rememberMe()) {
            cookie.maxAge(token.ttl());
        }
        return cookie.build();
    }

    /** Max-Age=0 tells the browser to delete the cookie. */
    public ResponseCookie clear() {
        return base("").maxAge(0).build();
    }

    public String read(HttpServletRequest request) {
        Cookie cookie = WebUtils.getCookie(request, name);
        return cookie == null ? null : cookie.getValue();
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        return ResponseCookie.from(name, value)
                .httpOnly(true)
                .secure(secure)
                .sameSite("Strict")
                .path(COOKIE_PATH);
    }
}
