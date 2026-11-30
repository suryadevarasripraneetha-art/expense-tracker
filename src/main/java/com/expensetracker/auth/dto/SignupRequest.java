package com.expensetracker.auth.dto;

import com.expensetracker.common.validation.StrongPassword;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SignupRequest(
        @Schema(example = "Ana Silva")
        @NotBlank @Size(max = 100) String fullName,

        @Schema(example = "ana@example.com")
        @NotBlank @Email @Size(max = 255) String email,

        @Schema(example = "Secret123")
        @NotBlank @StrongPassword String password) {
}
