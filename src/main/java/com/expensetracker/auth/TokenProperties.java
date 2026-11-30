package com.expensetracker.auth;

import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/** {@code app.tokens.*}: how long emailed links stay valid. */
@Validated
@ConfigurationProperties(prefix = "app.tokens")
public record TokenProperties(@NotNull Duration verifyEmailTtl, @NotNull Duration resetPasswordTtl) {

    public Duration ttlFor(TokenType type) {
        return type == TokenType.VERIFY_EMAIL ? verifyEmailTtl : resetPasswordTtl;
    }
}
