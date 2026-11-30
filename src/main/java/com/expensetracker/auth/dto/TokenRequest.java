package com.expensetracker.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The token from an email link (?token=...). */
public record TokenRequest(@NotBlank @Size(max = 100) String token) {
}
