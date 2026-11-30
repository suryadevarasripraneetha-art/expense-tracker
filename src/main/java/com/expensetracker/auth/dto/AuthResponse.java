package com.expensetracker.auth.dto;

import com.expensetracker.user.dto.UserResponse;

/**
 * Returned by login and refresh. The refresh token is NOT here: it travels only
 * in an HttpOnly cookie, which JavaScript can't read (protection against XSS).
 */
public record AuthResponse(String accessToken, String tokenType, long expiresIn, UserResponse user) {

    public static AuthResponse bearer(String accessToken, long expiresInSeconds, UserResponse user) {
        return new AuthResponse(accessToken, "Bearer", expiresInSeconds, user);
    }
}
