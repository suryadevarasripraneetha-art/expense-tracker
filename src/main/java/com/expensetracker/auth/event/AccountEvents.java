package com.expensetracker.auth.event;

/**
 * Application events about accounts. Records make good events: small, immutable,
 * and carrying only ids (listeners load fresh data themselves).
 */
public final class AccountEvents {

    private AccountEvents() {
    }

    /** A verification email should be sent (after signup, or "resend"). */
    public record VerificationEmailRequested(Long userId) {
    }

    /** Someone asked for a password-reset link for this (existing, enabled) account. */
    public record PasswordResetRequested(Long userId) {
    }

    /** The password was changed (in settings or via a reset link). */
    public record PasswordChanged(Long userId) {
    }
}
