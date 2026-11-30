package com.expensetracker.auth;

import com.expensetracker.common.exception.BusinessException;
import com.expensetracker.security.SecurityProperties;
import com.expensetracker.user.User;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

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

    private static final int TOKEN_BYTES = 32; // 256 random bits
    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository repository;
    private final Duration rememberMeTtl;
    private final Duration sessionTtl;

    public RefreshTokenService(RefreshTokenRepository repository, SecurityProperties properties) {
        this.repository = repository;
        this.rememberMeTtl = properties.refreshToken().rememberMeTtl();
        this.sessionTtl = properties.refreshToken().sessionTtl();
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
        String raw = newRandomToken();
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

        if (current.isRevoked()) {
            log.warn("Refresh token reuse detected for user {} - revoking all sessions", current.getUser().getId());
            repository.revokeAllForUser(current.getUser().getId(), now);
            throw invalidToken();
        }
        if (current.isExpired(now) || !current.getUser().isEnabled()) {
            throw invalidToken();
        }

        current.revoke(now); // saved automatically at commit (JPA dirty checking)
        IssuedToken next = issue(current.getUser(), current.isRememberMe());
        return new Rotation(current.getUser(), next);
    }

    /** Logout on this device. Unknown or already-revoked tokens are simply ignored. */
    @Transactional
    public void revoke(String rawToken) {
        repository.findByTokenHash(hash(rawToken)).ifPresent(t -> t.revoke(Instant.now()));
    }

    /** Logout everywhere, e.g. after a password change or when an admin disables the account. */
    @Transactional
    public int revokeAllForUser(Long userId) {
        return repository.revokeAllForUser(userId, Instant.now());
    }

    private static BusinessException invalidToken() {
        return new BusinessException(HttpStatus.UNAUTHORIZED, "Refresh token is invalid or expired. Please log in again.");
    }

    private static String newRandomToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /**
     * SHA-256 is fine here (unlike passwords) because the token is 256 random bits:
     * there's nothing to guess, so a slow hash like BCrypt isn't needed.
     */
    static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
