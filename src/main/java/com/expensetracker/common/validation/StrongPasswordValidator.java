package com.expensetracker.common.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/** The logic behind {@link StrongPassword}. */
public class StrongPasswordValidator implements ConstraintValidator<StrongPassword, String> {

    static final int MIN_LENGTH = 8;
    static final int MAX_LENGTH = 72;

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true; // "required" is @NotBlank's job; keep each rule single-purpose
        }
        return isStrong(value);
    }

    /** Also used outside validation, e.g. to check the admin password from .env. */
    public static boolean isStrong(String value) {
        return value.length() >= MIN_LENGTH
                && value.length() <= MAX_LENGTH
                && value.chars().anyMatch(Character::isLetter)
                && value.chars().anyMatch(Character::isDigit);
    }
}
