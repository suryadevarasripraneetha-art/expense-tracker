package com.expensetracker.security;

import com.expensetracker.audit.AuditService;
import com.expensetracker.user.User;
import com.expensetracker.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LoginAttemptServiceTest {

    @Mock UserRepository userRepository;
    @Mock AuditService auditService;

    LoginAttemptService service;
    User user;

    @BeforeEach
    void setUp() {
        SecurityProperties properties = new SecurityProperties(
                new SecurityProperties.Jwt("unused", "test", Duration.ofMinutes(15)),
                new SecurityProperties.RefreshToken("refresh_token", false, Duration.ofDays(30), Duration.ofHours(12), Duration.ofSeconds(10)),
                new SecurityProperties.Lockout(3, Duration.ofMinutes(15)));
        service = new LoginAttemptService(userRepository, properties, auditService);
        user = new User("Ana", "ana@example.com", "hash");
        user.setId(7L);
    }

    @Test
    void locksAccountAfterMaxFailedAttempts() {
        when(userRepository.findByEmail("ana@example.com")).thenReturn(Optional.of(user));

        service.onLoginFailure(failure("ana@example.com"));
        service.onLoginFailure(failure("ana@example.com"));
        assertThat(user.getFailedLoginAttempts()).isEqualTo(2);
        assertThat(user.isLocked()).isFalse();

        service.onLoginFailure(failure("ana@example.com")); // 3rd = max

        assertThat(user.isLocked()).isTrue();
        assertThat(user.getLockedUntil()).isAfter(Instant.now().plus(Duration.ofMinutes(14)));
        assertThat(user.getFailedLoginAttempts()).isZero(); // counter restarts after the lock
    }

    @Test
    void unknownEmailIsIgnored() {
        when(userRepository.findByEmail("ghost@example.com")).thenReturn(Optional.empty());

        service.onLoginFailure(failure("ghost@example.com")); // must not throw
    }

    @Test
    void successfulLoginResetsTheCounter() {
        user.setFailedLoginAttempts(2);
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        AppUserDetails details = new AppUserDetails(user);

        service.onLoginSuccess(new AuthenticationSuccessEvent(
                UsernamePasswordAuthenticationToken.authenticated(details, null, details.getAuthorities())));

        assertThat(user.getFailedLoginAttempts()).isZero();
    }

    private static AuthenticationFailureBadCredentialsEvent failure(String email) {
        return new AuthenticationFailureBadCredentialsEvent(
                UsernamePasswordAuthenticationToken.unauthenticated(email, "wrong"),
                new BadCredentialsException("bad credentials"));
    }
}
