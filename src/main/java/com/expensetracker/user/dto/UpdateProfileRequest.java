package com.expensetracker.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @Schema(example = "Ana Maria Silva")
        @NotBlank @Size(max = 100) String fullName) {
}
