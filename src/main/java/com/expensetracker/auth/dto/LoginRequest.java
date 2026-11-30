package com.expensetracker.auth.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @Schema(example = "ana@example.com")
        @NotBlank @Email String email,

        @Schema(example = "Secret123")
        @NotBlank String password,

        @Schema(description = "true = stay logged in for 30 days; false = until the browser closes")
        boolean rememberMe) {
}
