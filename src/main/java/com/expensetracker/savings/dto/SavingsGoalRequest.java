package com.expensetracker.savings.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record SavingsGoalRequest(
        @Schema(example = "Emergency fund")
        @NotBlank @Size(max = 100) String name,

        @Schema(example = "100000")
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal targetAmount,

        @Schema(example = "2027-12-31", description = "Optional deadline")
        LocalDate targetDate) {
}
