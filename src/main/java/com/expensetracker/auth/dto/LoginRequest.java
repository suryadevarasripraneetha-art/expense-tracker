package com.expensetracker.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * rememberMe is a Boolean (object), not a boolean: Jackson 3 rejects a MISSING value
 * for a primitive field by default (FAIL_ON_NULL_FOR_PRIMITIVES), which would turn
 * {"email": ..., "password": ...} without rememberMe into a 400 error.
 */
public record LoginRequest(
        @Schema(example = "ana@example.com")
        @NotBlank @Email String email,

        @Schema(example = "Secret123")
        @NotBlank String password,

        @Schema(description = "true = stay logged in for 30 days; false/missing = until the browser closes")
        Boolean rememberMe) {

    public boolean rememberMeOrFalse() {
        return Boolean.TRUE.equals(rememberMe);
    }
}
