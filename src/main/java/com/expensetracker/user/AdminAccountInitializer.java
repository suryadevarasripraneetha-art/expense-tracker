package com.expensetracker.user;

import com.expensetracker.auth.AuthService;
import com.expensetracker.common.validation.StrongPasswordValidator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs once at startup (ApplicationRunner) and creates the first ADMIN account
 * from app.admin.* (.env: ADMIN_EMAIL, ADMIN_PASSWORD) if it doesn't exist yet.
 * Without this, nobody could ever reach the admin endpoints.
 */
@Slf4j
@Component
public class AdminAccountInitializer implements ApplicationRunner {

    private final AdminProperties admin;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminAccountInitializer(AdminProperties admin, UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.admin = admin;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!admin.isConfigured()) {
            log.info("No ADMIN_EMAIL/ADMIN_PASSWORD configured - skipping admin account creation");
            return;
        }
        String email = AuthService.normalizeEmail(admin.email());
        if (userRepository.existsByEmail(email)) {
            return; // already created on an earlier start
        }
        if (!StrongPasswordValidator.isStrong(admin.password())) {
            log.error("ADMIN_PASSWORD is too weak (8-72 chars, letter + digit) - admin account NOT created");
            return;
        }
        String name = (admin.name() == null || admin.name().isBlank()) ? "Administrator" : admin.name().trim();
        User user = new User(name, email, passwordEncoder.encode(admin.password()));
        user.setRole(Role.ADMIN);
        user.setEmailVerified(true); // configured by the operator, nothing to verify
        userRepository.save(user);
        log.info("Created admin account {}", email); // never log the password
    }
}
