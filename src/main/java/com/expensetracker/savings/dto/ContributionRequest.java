package com.expensetracker.savings.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Positive = put money in, negative = take money out. */
public record ContributionRequest(
        @Schema(example = "5000", description = "Positive to deposit, negative to withdraw")
        @NotNull @Digits(integer = 10, fraction = 2) BigDecimal amount) {
}
