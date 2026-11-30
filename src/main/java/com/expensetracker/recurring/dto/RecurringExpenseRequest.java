package com.expensetracker.recurring.dto;

import com.expensetracker.expense.PaymentMethod;
import com.expensetracker.recurring.Frequency;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record RecurringExpenseRequest(
        @Schema(example = "15000") @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal amount,
        @Schema(example = "2") @NotNull Long categoryId,
        @Schema(example = "Rent") @NotBlank @Size(max = 255) String description,
        @Schema(example = "BANK_TRANSFER") PaymentMethod paymentMethod,
        @Schema(example = "MONTHLY") @NotNull Frequency frequency,
        @Schema(example = "2026-12-01") @NotNull LocalDate startDate,
        @Schema(description = "Optional last day") LocalDate endDate,
        @Schema(description = "Default true") Boolean active) {

    @Schema(hidden = true)
    @AssertTrue(message = "endDate must not be before startDate")
    public boolean isDatesValid() {
        return startDate == null || endDate == null || !endDate.isBefore(startDate);
    }
}
