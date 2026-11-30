package com.expensetracker.auth.dto;

import com.expensetracker.common.validation.StrongPassword;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(@NotBlank @Size(max = 100) String token,
                                   @NotBlank @StrongPassword String newPassword) {
}
