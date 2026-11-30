package com.expensetracker.category.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CategoryRequest(
        @Schema(example = "Pets")
        @NotBlank @Size(max = 50) String name,

        @Schema(example = "#2a9d8f", description = "Hex colour #RRGGBB (optional)")
        @Pattern(regexp = "^#[0-9a-fA-F]{6}$", message = "must be a hex colour like #2a9d8f") String color) {
}
