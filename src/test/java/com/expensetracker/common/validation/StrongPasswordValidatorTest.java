package com.expensetracker.common.validation;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Parameterized tests: the same test method runs once per value. */
class StrongPasswordValidatorTest {

    private final StrongPasswordValidator validator = new StrongPasswordValidator();

    @ParameterizedTest
    @ValueSource(strings = {"Secret123", "abcdefg1", "PASSWORD9", "ünïcödé12"})
    void acceptsStrongPasswords(String password) {
        assertThat(validator.isValid(password, null)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Short1",       // too short
            "onlyletters",  // no digit
            "12345678",     // no letter
            ""              // empty
    })
    void rejectsWeakPasswords(String password) {
        assertThat(validator.isValid(password, null)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(ints = {73, 100})
    void rejectsPasswordsLongerThanBcryptLimit(int length) {
        String tooLong = "a1" + "x".repeat(length - 2);
        assertThat(validator.isValid(tooLong, null)).isFalse();
    }

    @org.junit.jupiter.api.Test
    void nullIsLeftToNotBlank() {
        assertThat(validator.isValid(null, null)).isTrue();
    }
}
