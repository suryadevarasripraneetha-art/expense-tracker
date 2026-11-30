package com.expensetracker.budget.dto;

import com.expensetracker.budget.BudgetPeriod;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record BudgetRequest(
        @Schema(example = "Food budget")
        @NotBlank @Size(max = 100) String name,

        @Schema(example = "5000.00")
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal amount,

        @Schema(example = "1", description = "Leave empty for a limit on ALL spending")
        Long categoryId,

        @Schema(example = "MONTHLY")
        @NotNull BudgetPeriod period,

        @Schema(description = "Only for CUSTOM", example = "2026-12-20")
        LocalDate startDate,

        @Schema(description = "Only for CUSTOM", example = "2027-01-05")
        LocalDate endDate,

        @Schema(description = "Warn at this % of the limit (default 80)", example = "80")
        @Min(1) @Max(100) Integer alertThresholdPercent,

        @Schema(description = "Default true")
        Boolean active) {

    /**
     * Cross-field validation: rules that involve more than one field.
     * Bean Validation calls this "isXxx()" method and reports the message if it returns false.
     */
    @Schema(hidden = true)
    @AssertTrue(message = "CUSTOM budgets need startDate <= endDate; WEEKLY/MONTHLY budgets must not have dates")
    public boolean isPeriodDatesValid() {
        if (period == null) {
            return true; // @NotNull reports that
        }
        if (period == BudgetPeriod.CUSTOM) {
            return startDate != null && endDate != null && !startDate.isAfter(endDate);
        }
        return startDate == null && endDate == null;
    }
}
