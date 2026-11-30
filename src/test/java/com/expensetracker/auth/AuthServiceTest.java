package com.expensetracker.auth;

import com.expensetracker.audit.AuditService;
import com.expensetracker.auth.dto.LoginRequest;
import com.expensetracker.auth.dto.SignupRequest;
import com.expensetracker.auth.event.AccountEvents;
import com.expensetracker.common.exception.BusinessException;
import com.expensetracker.security.TokenService;
import com.expensetracker.user.Role;
import com.expensetracker.user.User;
import com.expensetracker.user.UserRepository;
import com.expensetracker.user.dto.UserResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pure unit test with Mockito: every dependency is a fake ("mock"), so we test
 * AuthService's own logic only. No Spring, no database, runs in milliseconds.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock AuthenticationManager authenticationManager;
    @Mock TokenService tokenService;
    @Mock RefreshTokenService refreshTokenService;
    @Mock UserTokenService userTokenService;
    @Mock ApplicationEventPublisher events;
    @Mock AuditService auditService;

    @InjectMocks AuthService authService; // built with the mocks above

    @Test
    void signupNormalizesEmailTrimsNameAndHashesPassword() {
        when(userRepository.existsByEmail("ana@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Secret123")).thenReturn("{bcrypt}hashed");
        when(userRepository.save(any(User.class))).thenAnswer(call -> call.getArgument(0));

        UserResponse response = authService.signup(new SignupRequest("  Ana Silva ", "  Ana@Example.COM ", "Secret123"));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("ana@example.com");
        assertThat(saved.getValue().getFullName()).isEqualTo("Ana Silva");
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("{bcrypt}hashed"); // never the plain password
        assertThat(response.role()).isEqualTo(Role.USER);
        verify(events).publishEvent(any(AccountEvents.VerificationEmailRequested.class)); // email is sent after commit
    }

    @Test
    void signupRejectsDuplicateEmailWith409() {
        when(userRepository.existsByEmail("ana@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.signup(new SignupRequest("Ana", "ana@example.com", "Secret123")))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already registered")
                .extracting("status").isEqualTo(HttpStatus.CONFLICT);
        verify(userRepository, never()).save(any());
    }

    @Test
    void wrongPasswordGives401() {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("ana@example.com", "nope", false)))
                .isInstanceOf(BusinessException.class)
                .extracting("status").isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void lockedAccountGives423() {
        when(authenticationManager.authenticate(any())).thenThrow(new LockedException("locked"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("ana@example.com", "Secret123", false)))
                .extracting("status").isEqualTo(HttpStatus.LOCKED);
    }

    @Test
    void disabledAccountGives403() {
        when(authenticationManager.authenticate(any())).thenThrow(new DisabledException("disabled"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("ana@example.com", "Secret123", false)))
                .extracting("status").isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void refreshWithoutCookieGives401() {
        assertThatThrownBy(() -> authService.refresh(null))
                .extracting("status").isEqualTo(HttpStatus.UNAUTHORIZED);
    }
}
