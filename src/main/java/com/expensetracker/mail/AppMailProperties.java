package com.expensetracker.mail;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** {@code app.mail.*}: sender address and the base URL used for links inside emails. */
@Validated
@ConfigurationProperties(prefix = "app.mail")
public record AppMailProperties(@NotBlank String from, @NotBlank String linkBaseUrl) {

    /** linkBaseUrl + path, without a double slash. */
    public String link(String pathAndQuery) {
        String base = linkBaseUrl.endsWith("/") ? linkBaseUrl.substring(0, linkBaseUrl.length() - 1) : linkBaseUrl;
        return base + pathAndQuery;
    }
}
