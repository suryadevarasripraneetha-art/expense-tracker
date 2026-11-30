package com.expensetracker.security;

import com.expensetracker.audit.AuditAction;
import com.expensetracker.audit.AuditService;
import com.expensetracker.user.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

/**
 * Brute-force protection: after N wrong passwords in a row, lock the account for a while.
 * <p>
 * Uses <b>Spring events</b>: the AuthenticationManager publishes an event after every
 * login attempt, and these {@code @EventListener} methods react to it. Login code
 * doesn't need to know this class exists (loose coupling).
 */
@Slf4j
@Service
public class LoginAttemptService {

    private final UserRepository userRepository;
    private final AuditService auditService;
    private final int maxAttempts;
    private final Duration lockDuration;

    public LoginAttemptService(UserRepository userRepository, SecurityProperties properties, AuditService auditService) {
        this.userRepository = userRepository;
        this.auditService = auditService;
        this.maxAttempts = properties.lockout().maxAttempts();
        this.lockDuration = properties.lockout().duration();
    }

    @EventListener
    @Transactional
    public void onLoginFailure(AuthenticationFailureBadCredentialsEvent event) {
        String email = event.getAuthentication().getName();
        var account = userRepository.findByEmail(email);
        auditService.record(account.map(u -> u.getId()).orElse(null), email, AuditAction.LOGIN_FAILED, null);
        account.ifPresent(user -> {
            int attempts = user.getFailedLoginAttempts() + 1;
            if (attempts >= maxAttempts) {
                user.setLockedUntil(Instant.now().plus(lockDuration));
                user.setFailedLoginAttempts(0);
                log.warn("Account {} locked for {} after {} failed logins", user.getId(), lockDuration, attempts);
                auditService.record(user.getId(), email, AuditAction.ACCOUNT_LOCKED, "Locked for " + lockDuration.toMinutes() + " minutes");
            } else {
                user.setFailedLoginAttempts(attempts);
            }
        });
    }

    @EventListener
    @Transactional
    public void onLoginSuccess(AuthenticationSuccessEvent event) {
        // JWT-authenticated API requests also raise success events; only react to real logins.
        if (!(event.getAuthentication().getPrincipal() instanceof AppUserDetails details)) {
            return;
        }
        auditService.record(details.getId(), details.getUsername(), AuditAction.LOGIN_SUCCESS, null);
        userRepository.findById(details.getId()).ifPresent(user -> {
            if (user.getFailedLoginAttempts() != 0 || user.getLockedUntil() != null) {
                user.setFailedLoginAttempts(0);
                user.setLockedUntil(null);
            }
        });
    }
}
