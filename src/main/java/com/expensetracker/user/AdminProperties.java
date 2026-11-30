package com.expensetracker.user;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code app.admin.*}: the first admin account, created at startup by
 * {@link AdminAccountInitializer} if it doesn't exist yet. Leave email blank to skip.
 */
@ConfigurationProperties(prefix = "app.admin")
public record AdminProperties(String name, String email, String password) {

    public boolean isConfigured() {
        return email != null && !email.isBlank() && password != null && !password.isBlank();
    }
}
