package com.expensetracker.user;

import com.expensetracker.security.CurrentUserId;
import com.expensetracker.user.dto.ChangePasswordRequest;
import com.expensetracker.user.dto.UpdatePreferencesRequest;
import com.expensetracker.user.dto.UpdateProfileRequest;
import com.expensetracker.user.dto.UserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * "My account" endpoints. The user id always comes from the verified token
 * ({@link CurrentUserId}), never from the URL, so nobody can read or change
 * someone else's profile.
 */
@Tag(name = "My account")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/users/me")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @Operation(summary = "My profile")
    @GetMapping
    public UserResponse me(@CurrentUserId Long userId) {
        return userService.getProfile(userId);
    }

    @Operation(summary = "Change my name")
    @PutMapping
    public UserResponse updateProfile(@CurrentUserId Long userId, @Valid @RequestBody UpdateProfileRequest request) {
        return userService.updateProfile(userId, request);
    }

    @Operation(summary = "Email preferences", description = "monthlyReportEmail: send the monthly summary on the 1st")
    @PutMapping("/preferences")
    public UserResponse updatePreferences(@CurrentUserId Long userId, @Valid @RequestBody UpdatePreferencesRequest request) {
        return userService.updatePreferences(userId, request);
    }

    @Operation(summary = "Change my password", description = "Also logs out all devices.")
    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(@CurrentUserId Long userId, @Valid @RequestBody ChangePasswordRequest request) {
        userService.changePassword(userId, request);
        return ResponseEntity.noContent().build();
    }
}
