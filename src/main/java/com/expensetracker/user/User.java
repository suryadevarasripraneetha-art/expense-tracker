package com.expensetracker.user;

import com.expensetracker.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * A person who can log in. Maps to the "users" table (see V1__create_users.sql).
 * id, createdAt, updatedAt and version come from BaseEntity.
 */
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // JPA needs an empty constructor
@Entity
@Table(name = "users")
public class User extends BaseEntity {

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(nullable = false, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING) // store "USER"/"ADMIN", not 0/1
    @Column(nullable = false, length = 20)
    private Role role = Role.USER;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(name = "failed_login_attempts", nullable = false)
    private int failedLoginAttempts = 0;

    @Column(name = "locked_until")
    private Instant lockedUntil;

    /** Set once the user clicks the link in the verification email. */
    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified = false;

    /** Preference: send the monthly summary email on the 1st. */
    @Column(name = "monthly_report_email", nullable = false)
    private boolean monthlyReportEmail = true;

    /** Used when someone signs up. */
    public User(String fullName, String email, String passwordHash) {
        this.fullName = fullName;
        this.email = email;
        this.passwordHash = passwordHash;
    }

    /** True while the account is temporarily locked after too many wrong passwords. */
    public boolean isLocked() {
        return lockedUntil != null && lockedUntil.isAfter(Instant.now());
    }
}