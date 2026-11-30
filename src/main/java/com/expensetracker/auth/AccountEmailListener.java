package com.expensetracker.auth;

import com.expensetracker.auth.event.AccountEvents;
import com.expensetracker.mail.EmailTemplates;
import com.expensetracker.mail.MailService;
import com.expensetracker.notification.NotificationService;
import com.expensetracker.notification.NotificationType;
import com.expensetracker.user.UserRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Sends account emails in reaction to events.
 * <ul>
 *   <li>{@code @TransactionalEventListener}: runs only AFTER the publishing transaction
 *       commits. If signup rolled back, no "confirm your email" is sent for a user that
 *       doesn't exist. (fallbackExecution: also run if there was no transaction.)</li>
 *   <li>{@code @Async}: on a background thread, so the HTTP response isn't delayed.</li>
 *   <li>{@code @Transactional(REQUIRES_NEW)}: its own transaction to save the token.
 *       Spring requires REQUIRES_NEW (or NOT_SUPPORTED) here, because the original
 *       transaction is already finished.</li>
 * </ul>
 */
@Component
public class AccountEmailListener {

    private final UserRepository userRepository;
    private final UserTokenService tokenService;
    private final TokenProperties tokenProperties;
    private final MailService mailService;
    private final EmailTemplates templates;
    private final NotificationService notificationService;

    public AccountEmailListener(UserRepository userRepository, UserTokenService tokenService, TokenProperties tokenProperties,
                                MailService mailService, EmailTemplates templates, NotificationService notificationService) {
        this.userRepository = userRepository;
        this.tokenService = tokenService;
        this.tokenProperties = tokenProperties;
        this.mailService = mailService;
        this.templates = templates;
        this.notificationService = notificationService;
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onVerificationRequested(AccountEvents.VerificationEmailRequested event) {
        userRepository.findById(event.userId()).filter(u -> !u.isEmailVerified()).ifPresent(user -> {
            String token = tokenService.issue(user, TokenType.VERIFY_EMAIL);
            mailService.send(templates.verifyEmail(user.getEmail(), user.getFullName(), token,
                    tokenProperties.verifyEmailTtl().toHours()));
        });
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onPasswordResetRequested(AccountEvents.PasswordResetRequested event) {
        userRepository.findById(event.userId()).ifPresent(user -> {
            String token = tokenService.issue(user, TokenType.RESET_PASSWORD);
            mailService.send(templates.resetPassword(user.getEmail(), user.getFullName(), token,
                    tokenProperties.resetPasswordTtl().toMinutes()));
        });
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onPasswordChanged(AccountEvents.PasswordChanged event) {
        userRepository.findById(event.userId()).ifPresent(user -> {
            mailService.send(templates.passwordChanged(user.getEmail(), user.getFullName()));
            notificationService.notify(user.getId(), NotificationType.SECURITY, "Password changed",
                    "Your password was changed and all devices were logged out.", null);
        });
    }
}
