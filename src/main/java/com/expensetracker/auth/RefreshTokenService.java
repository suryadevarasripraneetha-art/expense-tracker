package com.expensetracker.auth;

import com.expensetracker.audit.AuditAction;
import com.expensetracker.audit.AuditService;
import com.expensetracker.common.exception.BusinessException;
import com.expensetracker.security.SecurityProperties;
import com.expensetracker.user.User;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Issues, rotates and revokes refresh tokens.
 * <p>
 * <b>Rotation:</b> every refresh replaces the old token with a new one.
 * <b>Reuse detection:</b> if an already-replaced token shows up again, someone
 * probably copied it, so ALL of that user's sessions are revoked.
 */
@Slf4j
@Service
public class RefreshTokenService {

    private final RefreshTokenRepository repository;
    private final AuditService auditService;
    private final Duration rememberMeTtl;
    private final Duration sessionTtl;
    private final Duration reuseGrace;

    public RefreshTokenService(RefreshTokenRepository repository, SecurityProperties properties, AuditService auditService) {
        this.repository = repository;
        this.auditService = auditService;
        this.rememberMeTtl = properties.refreshToken().rememberMeTtl();
        this.sessionTtl = properties.refreshToken().sessionTtl();
        this.reuseGrace = properties.refreshToken().reuseGrace();
    }

    /** The raw token goes into the cookie; it's never stored. */
    public record IssuedToken(String rawValue, boolean rememberMe, Duration ttl, Instant expiresAt) {
    }

    /** Result of a successful refresh: who it is, and their new token. */
    public record Rotation(User user, IssuedToken newToken) {
    }

    @Transactional
    public IssuedToken issue(User user, boolean rememberMe) {
        Duration ttl = rememberMe ? rememberMeTtl : sessionTtl;
        Instant expiresAt = Instant.now().plus(ttl);
        String raw = SecureTokens.newToken();
        repository.save(new RefreshToken(user, hash(raw), rememberMe, expiresAt));
        return new IssuedToken(raw, rememberMe, ttl, expiresAt);
    }

    /**
     * noRollbackFor: when reuse is detected we revoke everything AND throw.
     * By default an exception rolls the transaction back, which would undo the
     * revocation, so we tell Spring to commit anyway for BusinessException.
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public Rotation rotate(String rawToken) {
        Instant now = Instant.now();
        RefreshToken current = repository.findByTokenHash(hash(rawToken))
                .orElseThrow(RefreshTokenService::invalidToken);

        if (current.isRevoked() && current.isRecentlyRotated(now, reuseGrace) && current.getUser().isEnabled()) {
            // Two tabs / parallel requests refreshed with the same cookie a moment apart.
            // Give this caller its own new token instead of treating it as theft.
            return new Rotation(current.getUser(), issue(current.getUser(), current.isRememberMe()));
        }
        if (current.isRevoked()) {
            log.warn("Refresh token reuse detected for user {} - revoking all sessions", current.getUser().getId());
            repository.revokeAllForUser(current.getUser().getId(), now);
            auditService.record(current.getUser().getId(), current.getUser().getEmail(),
                    AuditAction.REFRESH_TOKEN_REUSE, "Old refresh token used again; all sessions revoked");
            throw invalidToken();
        }
        if (current.isExpired(now) || !current.getUser().isEnabled()) {
            throw invalidToken();
        }

        current.markRotated(now); // saved automatically at commit (JPA dirty checking)
        IssuedToken next = issue(current.getUser(), current.isRememberMe());
        return new Rotation(current.getUser(), next);
    }

    /** Logout on this device; returns the token's user id. Unknown tokens are simply ignored. */
    @Transactional
    public Optional<Long> revoke(String rawToken) {
        return repository.findByTokenHash(hash(rawToken)).map(token -> {
            token.revoke(Instant.now());
            return token.getUser().getId();
        });
    }

    /** Logout everywhere, e.g. after a password change or when an admin disables the account. */
    @Transactional
    public int revokeAllForUser(Long userId) {
        return repository.revokeAllForUser(userId, Instant.now());
    }

    private static BusinessException invalidToken() {
        return new BusinessException(HttpStatus.UNAUTHORIZED, "Refresh token is invalid or expired. Please log in again.");
    }


    static String hash(String rawToken) {
        return SecureTokens.sha256(rawToken);
    }
}
