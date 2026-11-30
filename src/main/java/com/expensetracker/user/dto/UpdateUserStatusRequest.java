package com.expensetracker.user.dto;

import jakarta.validation.constraints.NotNull;

/** Boolean (object) instead of boolean so that a missing value is rejected, not silently false. */
public record UpdateUserStatusRequest(@NotNull Boolean enabled) {
}
