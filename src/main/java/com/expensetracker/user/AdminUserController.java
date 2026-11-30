package com.expensetracker.user;

import com.expensetracker.common.web.PageResponse;
import com.expensetracker.user.dto.UpdateUserStatusRequest;
import com.expensetracker.user.dto.UserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin-only user management.
 * Protected twice ("defense in depth"): the URL rule /api/admin/** in SecurityConfig
 * AND @PreAuthorize here, so the rule still holds if someone changes the URL config.
 */
@Tag(name = "Admin: users")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('ADMIN')")
@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    private final UserService userService;

    public AdminUserController(UserService userService) {
        this.userService = userService;
    }

    @Operation(summary = "List users", description = "Paged: ?page=0&size=20&sort=createdAt,desc")
    @GetMapping
    public PageResponse<UserResponse> list(@PageableDefault(size = 20, sort = "id", direction = Sort.Direction.ASC) Pageable pageable) {
        return userService.listUsers(pageable);
    }

    @Operation(summary = "Enable or disable an account", description = "Disabling also logs the user out everywhere.")
    @PatchMapping("/{id}/status")
    public UserResponse setStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                  @Valid @RequestBody UpdateUserStatusRequest request) {
        return userService.setEnabled(UserController.userId(jwt), id, request.enabled());
    }
}
