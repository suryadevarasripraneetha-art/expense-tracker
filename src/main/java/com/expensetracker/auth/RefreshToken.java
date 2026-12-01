package com.expensetracker.auth;

import com.expensetracker.common.entity.BaseEntity;
import com.expensetracker.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * One login session on one device. The browser keeps the raw token in an
 * HttpOnly cookie; the database keeps only its SHA-256 hash.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "refresh_tokens")
public class RefreshToken extends BaseEntity {

    /** Many tokens belong to one user (one per device / login). LAZY = load the user only when needed. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;

    @Column(name = "remember_me", nullable = false)
    private boolean rememberMe;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    /** Set when this token was replaced by a newer one (rotation), not when it was logged out. */
    @Column(name = "rotated_at")
    private Instant rotatedAt;

    public RefreshToken(User user, String tokenHash, boolean rememberMe, Instant expiresAt) {
        this.user = user;
        this.tokenHash = tokenHash;
        this.rememberMe = rememberMe;
        this.expiresAt = expiresAt;
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    public boolean isExpired(Instant now) {
        return !expiresAt.isAfter(now);
    }

    public void revoke(Instant now) {
        if (revokedAt == null) {
            revokedAt = now;
        }
    }

    public void markRotated(Instant now) {
        revoke(now);
        rotatedAt = now;
    }

    /** Replaced by rotation less than {@code grace} ago (e.g. two tabs refreshing at the same moment). */
    public boolean isRecentlyRotated(Instant now, java.time.Duration grace) {
        return rotatedAt != null && rotatedAt.plus(grace).isAfter(now);
    }
}
