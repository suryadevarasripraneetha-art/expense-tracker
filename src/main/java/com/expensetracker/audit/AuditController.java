package com.expensetracker.audit;

import com.expensetracker.common.web.PageResponse;
import com.expensetracker.security.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Activity log", description = "Logins and security events (stored in MongoDB)")
@SecurityRequirement(name = "bearerAuth")
@RestController
public class AuditController {

    private final AuditService auditService;

    public AuditController(AuditService auditService) {
        this.auditService = auditService;
    }

    @Operation(summary = "My recent account activity", description = "Logins, failed logins, password changes...")
    @GetMapping("/api/users/me/activity")
    public PageResponse<AuditService.AuditEventResponse> myActivity(@CurrentUserId Long userId,
                                                                    @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return auditService.forUser(userId, pageable);
    }

    @Operation(summary = "Admin: audit log", description = "Optional ?userId= filter")
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/api/admin/audit")
    public PageResponse<AuditService.AuditEventResponse> all(@RequestParam(required = false) Long userId,
                                                             @ParameterObject @PageableDefault(size = 50) Pageable pageable) {
        return auditService.all(userId, pageable);
    }
}
