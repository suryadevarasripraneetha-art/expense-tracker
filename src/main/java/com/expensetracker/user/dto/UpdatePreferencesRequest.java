package com.expensetracker.user.dto;

import jakarta.validation.constraints.NotNull;

public record UpdatePreferencesRequest(@NotNull Boolean monthlyReportEmail) {
}
