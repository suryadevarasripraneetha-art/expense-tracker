package com.expensetracker.auth;

import com.expensetracker.audit.AuditAction;
import com.expensetracker.audit.AuditService;
import com.expensetracker.auth.dto.AuthResponse;
import com.expensetracker.auth.dto.LoginRequest;
import com.expensetracker.auth.dto.SignupRequest;
import com.expensetracker.auth.event.AccountEvents;
import com.expensetracker.common.exception.BusinessException;
import com.expensetracker.security.AppUserDetails;
import com.expensetracker.security.TokenService;
import com.expensetracker.user.User;
import com.expensetracker.user.UserRepository;
import com.expensetracker.user.dto.UserResponse;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/** Signup, login, refresh, logout, email verification and password reset. */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final TokenService tokenService;
    private final RefreshTokenService refreshTokenService;
    private final UserTokenService userTokenService;
    private final ApplicationEventPublisher events;
    private final AuditService auditService;

    // Constructor injection: dependencies are explicit, final, and easy to mock in tests.
    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       TokenService tokenService,
                       RefreshTokenService refreshTokenService,
                       UserTokenService userTokenService,
                       ApplicationEventPublisher events,
                       AuditService auditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.tokenService = tokenService;
        this.refreshTokenService = refreshTokenService;
        this.userTokenService = userTokenService;
        this.events = events;
        this.auditService = auditService;
    }

    /** What the controller needs after login/refresh: the JSON body + the cookie value. */
    public record LoginResult(AuthResponse body, RefreshTokenService.IssuedToken refreshToken) {
    }

    /** Creates the account and asks for a verification email (sent after commit, in the background). */
    @Transactional
    public UserResponse signup(SignupRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new BusinessException(HttpStatus.CONFLICT, "Email is already registered");
        }
        User user = userRepository.save(new User(request.fullName().trim(), email, passwordEncoder.encode(request.password())));
        events.publishEvent(new AccountEvents.VerificationEmailRequested(user.getId()));
        auditService.record(user.getId(), email, AuditAction.SIGNUP, null);
        return UserResponse.from(user);
    }

    /**
     * Deliberately NOT @Transactional: a failed login throws, and a surrounding
     * transaction would roll back the "failed attempts" counter that
     * LoginAttemptService saves when it hears the failure event.
     */
    public LoginResult login(LoginRequest request) {
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(normalizeEmail(request.email()), request.password()));
        } catch (BadCredentialsException e) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
        } catch (LockedException e) {
            throw new BusinessException(HttpStatus.LOCKED,
                    "Account is temporarily locked after too many failed logins. Try again later.");
        } catch (DisabledException e) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Account is disabled. Contact an administrator.");
        }

        Long userId = ((AppUserDetails) authentication.getPrincipal()).getId();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
        return issueTokens(user, request.rememberMeOrFalse());
    }

    public LoginResult refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new BusinessException(HttpStatus.UNAUTHORIZED, "No refresh token. Please log in.");
        }
        RefreshTokenService.Rotation rotation = refreshTokenService.rotate(rawRefreshToken);
        TokenService.AccessToken access = tokenService.createAccessToken(rotation.user());
        AuthResponse body = AuthResponse.bearer(access.value(), access.expiresInSeconds(), UserResponse.from(rotation.user()));
        return new LoginResult(body, rotation.newToken());
    }

    public void logout(String rawRefreshToken) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            refreshTokenService.revoke(rawRefreshToken)
                    .ifPresent(userId -> auditService.record(userId, null, AuditAction.LOGOUT, null));
        }
    }

    public void logoutEverywhere(Long userId) {
        int revoked = refreshTokenService.revokeAllForUser(userId);
        auditService.record(userId, null, AuditAction.LOGOUT_ALL, revoked + " session(s) ended");
    }

    // ------------------------------------------------------------------ email verification

    @Transactional
    public void verifyEmail(String rawToken) {
        User user = userTokenService.consume(rawToken, TokenType.VERIFY_EMAIL);
        user.setEmailVerified(true);
        auditService.record(user.getId(), user.getEmail(), AuditAction.EMAIL_VERIFIED, null);
    }

    @Transactional(readOnly = true)
    public void resendVerification(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "Account is no longer active"));
        if (user.isEmailVerified()) {
            throw new BusinessException("Your email address is already verified");
        }
        events.publishEvent(new AccountEvents.VerificationEmailRequested(userId));
    }

    // ------------------------------------------------------------------ password reset

    /**
     * Always behaves the same whether or not the email exists (same response, the email
     * is sent in the background), so this endpoint can't be used to find registered emails.
     */
    @Transactional(readOnly = true)
    public void forgotPassword(String email) {
        String normalized = normalizeEmail(email);
        userRepository.findByEmail(normalized).filter(User::isEnabled).ifPresent(user -> {
            events.publishEvent(new AccountEvents.PasswordResetRequested(user.getId()));
            auditService.record(user.getId(), normalized, AuditAction.PASSWORD_RESET_REQUESTED, null);
        });
    }

    /** Sets the new password, unlocks the account and logs out every device. */
    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        User user = userTokenService.consume(rawToken, TokenType.RESET_PASSWORD);
        if (!user.isEnabled()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Account is disabled. Contact an administrator.");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        user.setEmailVerified(true); // they just proved they can read this mailbox
        refreshTokenService.revokeAllForUser(user.getId());
        events.publishEvent(new AccountEvents.PasswordChanged(user.getId()));
        auditService.record(user.getId(), user.getEmail(), AuditAction.PASSWORD_RESET, null);
    }

    private LoginResult issueTokens(User user, boolean rememberMe) {
        TokenService.AccessToken access = tokenService.createAccessToken(user);
        RefreshTokenService.IssuedToken refresh = refreshTokenService.issue(user, rememberMe);
        AuthResponse body = AuthResponse.bearer(access.value(), access.expiresInSeconds(), UserResponse.from(user));
        return new LoginResult(body, refresh);
    }

    /** "  Ana@Example.COM " and "ana@example.com" are the same account. */
    public static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
