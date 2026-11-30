package com.expensetracker.income.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record IncomeRequest(
        @Schema(example = "60000.00")
        @NotNull @DecimalMin(value = "0.01") @Digits(integer = 10, fraction = 2) BigDecimal amount,

        @Schema(example = "Salary")
        @NotBlank @Size(max = 100) String source,

        @Schema(example = "2026-11-01")
        @NotNull LocalDate receivedOn,

        @Schema(example = "November salary")
        @Size(max = 255) String note) {
}
