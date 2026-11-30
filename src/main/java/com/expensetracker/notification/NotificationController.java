package com.expensetracker.notification;

import com.expensetracker.common.web.PageResponse;
import com.expensetracker.security.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Tag(name = "Notifications", description = "In-app notifications (stored in MongoDB)")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @Operation(summary = "My notifications, newest first")
    @GetMapping
    public PageResponse<NotificationService.NotificationResponse> list(@CurrentUserId Long userId,
                                                                       @RequestParam(defaultValue = "false") boolean unreadOnly,
                                                                       @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return service.list(userId, unreadOnly, pageable);
    }

    @Operation(summary = "Number of unread notifications (for the bell badge)")
    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount(@CurrentUserId Long userId) {
        return Map.of("count", service.unreadCount(userId));
    }

    @Operation(summary = "Mark one as read")
    @PostMapping("/{id}/read")
    public ResponseEntity<Void> markRead(@CurrentUserId Long userId, @PathVariable String id) {
        service.markRead(userId, id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Mark all as read")
    @PostMapping("/read-all")
    public Map<String, Long> markAllRead(@CurrentUserId Long userId) {
        return Map.of("updated", service.markAllRead(userId));
    }

    @Operation(summary = "Delete one")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@CurrentUserId Long userId, @PathVariable String id) {
        service.delete(userId, id);
        return ResponseEntity.noContent().build();
    }
}
