package com.expensetracker.auth;

import com.expensetracker.auth.dto.AuthResponse;
import com.expensetracker.auth.dto.LoginRequest;
import com.expensetracker.auth.dto.SignupRequest;
import com.expensetracker.common.exception.BusinessException;
import com.expensetracker.security.AppUserDetails;
import com.expensetracker.security.TokenService;
import com.expensetracker.user.User;
import com.expensetracker.user.UserRepository;
import com.expensetracker.user.dto.UserResponse;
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

/** Signup, login, refresh and logout. */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final TokenService tokenService;
    private final RefreshTokenService refreshTokenService;

    // Constructor injection: dependencies are explicit, final, and easy to mock in tests.
    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager,
                       TokenService tokenService,
                       RefreshTokenService refreshTokenService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.tokenService = tokenService;
        this.refreshTokenService = refreshTokenService;
    }

    /** What the controller needs after login/refresh: the JSON body + the cookie value. */
    public record LoginResult(AuthResponse body, RefreshTokenService.IssuedToken refreshToken) {
    }

    @Transactional
    public UserResponse signup(SignupRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new BusinessException(HttpStatus.CONFLICT, "Email is already registered");
        }
        User user = new User(request.fullName().trim(), email, passwordEncoder.encode(request.password()));
        return UserResponse.from(userRepository.save(user));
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
        return issueTokens(user, request.rememberMe());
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
            refreshTokenService.revoke(rawRefreshToken);
        }
    }

    public void logoutEverywhere(Long userId) {
        refreshTokenService.revokeAllForUser(userId);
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
