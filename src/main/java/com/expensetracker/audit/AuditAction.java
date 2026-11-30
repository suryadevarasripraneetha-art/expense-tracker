package com.expensetracker.audit;

/** Security-relevant things that happen to an account. */
public enum AuditAction {
    SIGNUP,
    LOGIN_SUCCESS,
    LOGIN_FAILED,
    ACCOUNT_LOCKED,
    LOGOUT,
    LOGOUT_ALL,
    REFRESH_TOKEN_REUSE,
    EMAIL_VERIFIED,
    PASSWORD_CHANGED,
    PASSWORD_RESET_REQUESTED,
    PASSWORD_RESET,
    ACCOUNT_DISABLED,
    ACCOUNT_ENABLED
}
