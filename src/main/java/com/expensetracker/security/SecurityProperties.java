package com.expensetracker.security;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Typed view of the {@code app.security.*} settings in application.yml.
 * <p>
 * {@code @ConfigurationProperties} binds YAML keys to these records
 * (kebab-case "access-token-ttl" becomes {@code accessTokenTtl}, "15m" becomes a Duration).
 * {@code @Validated} makes the app refuse to start if a required value is missing.
 */
@Validated
@ConfigurationProperties(prefix = "app.security")
public record SecurityProperties(@Valid @NotNull Jwt jwt,
                                 @Valid @NotNull RefreshToken refreshToken,
                                 @Valid @NotNull Lockout lockout) {

    public record Jwt(@NotBlank String secret,
                      @NotBlank String issuer,
                      @NotNull Duration accessTokenTtl) {
    }

    /** reuseGrace: how long a just-rotated token may still be presented without triggering reuse detection. */
    public record RefreshToken(@NotBlank String cookieName,
                               boolean cookieSecure,
                               @NotNull Duration rememberMeTtl,
                               @NotNull Duration sessionTtl,
                               @NotNull Duration reuseGrace) {
    }

    public record Lockout(@Min(1) int maxAttempts,
                          @NotNull Duration duration) {
    }
}
