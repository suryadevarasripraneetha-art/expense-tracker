package com.expensetracker.user.dto;

import com.expensetracker.user.Role;
import com.expensetracker.user.User;

import java.time.Instant;

/**
 * What the API returns about a user. A DTO (Data Transfer Object) decides exactly
 * which fields leave the server: the password hash and lockout counters never do.
 */
public record UserResponse(Long id, String fullName, String email, Role role, boolean enabled,
                           boolean emailVerified, boolean monthlyReportEmail, Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getFullName(), user.getEmail(), user.getRole(), user.isEnabled(),
                user.isEmailVerified(), user.isMonthlyReportEmail(), user.getCreatedAt());
    }
}
