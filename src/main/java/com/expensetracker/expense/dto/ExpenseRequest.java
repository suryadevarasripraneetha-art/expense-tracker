package com.expensetracker.expense.dto;

import com.expensetracker.expense.PaymentMethod;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExpenseRequest(
        @Schema(example = "450.00")
        @NotNull @DecimalMin(value = "0.01") @Digits(integer = 10, fraction = 2) BigDecimal amount,

        @Schema(example = "1", description = "Id from GET /api/categories")
        @NotNull Long categoryId,

        @Schema(example = "2026-11-05")
        @NotNull LocalDate spentOn,

        @Schema(example = "Groceries")
        @NotBlank @Size(max = 255) String description,

        @Schema(example = "UPI")
        PaymentMethod paymentMethod) {
}
