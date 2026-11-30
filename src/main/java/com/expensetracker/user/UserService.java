package com.expensetracker.user;

import com.expensetracker.audit.AuditAction;
import com.expensetracker.audit.AuditService;
import com.expensetracker.auth.RefreshTokenService;
import com.expensetracker.auth.event.AccountEvents;
import com.expensetracker.common.exception.BusinessException;
import com.expensetracker.common.exception.ResourceNotFoundException;
import com.expensetracker.common.web.PageResponse;
import com.expensetracker.user.dto.ChangePasswordRequest;
import com.expensetracker.user.dto.UpdatePreferencesRequest;
import com.expensetracker.user.dto.UpdateProfileRequest;
import com.expensetracker.user.dto.UserResponse;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Profile actions for the logged-in user, plus admin user management. */
@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RefreshTokenService refreshTokenService;
    private final ApplicationEventPublisher events;
    private final AuditService auditService;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       RefreshTokenService refreshTokenService, ApplicationEventPublisher events,
                       AuditService auditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.refreshTokenService = refreshTokenService;
        this.events = events;
        this.auditService = auditService;
    }

    @Transactional
    public UserResponse updatePreferences(Long userId, UpdatePreferencesRequest request) {
        User user = activeUser(userId);
        user.setMonthlyReportEmail(request.monthlyReportEmail());
        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public UserResponse getProfile(Long userId) {
        return UserResponse.from(activeUser(userId));
    }

    @Transactional
    public UserResponse updateProfile(Long userId, UpdateProfileRequest request) {
        User user = activeUser(userId);
        user.setFullName(request.fullName().trim());
        return UserResponse.from(user); // no save() needed: dirty checking writes the change at commit
    }

    /** Changing the password logs out every device, in case the old password was stolen. */
    @Transactional
    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = activeUser(userId);
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BusinessException("Current password is incorrect");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BusinessException("New password must be different from the current one");
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        refreshTokenService.revokeAllForUser(userId);
        events.publishEvent(new AccountEvents.PasswordChanged(userId)); // security email after commit
        auditService.record(userId, user.getEmail(), AuditAction.PASSWORD_CHANGED, null);
    }

    // ---------- admin ----------

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> listUsers(Pageable pageable) {
        return PageResponse.from(userRepository.findAll(pageable), UserResponse::from);
    }

    @Transactional
    public UserResponse setEnabled(Long adminId, Long targetUserId, boolean enabled) {
        if (adminId.equals(targetUserId) && !enabled) {
            throw new BusinessException("You can't disable your own account");
        }
        User user = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User", targetUserId));
        user.setEnabled(enabled);
        if (!enabled) {
            refreshTokenService.revokeAllForUser(targetUserId);
        }
        auditService.record(targetUserId, user.getEmail(),
                enabled ? AuditAction.ACCOUNT_ENABLED : AuditAction.ACCOUNT_DISABLED, "by admin " + adminId);
        return UserResponse.from(user);
    }

    /**
     * The access token is valid for up to 15 minutes even if the account was
     * disabled meanwhile, so profile endpoints double-check the database.
     */
    private User activeUser(Long userId) {
        return userRepository.findById(userId)
                .filter(User::isEnabled)
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "Account is no longer active"));
    }
}
