package com.expensetracker.audit;

import com.expensetracker.common.web.PageResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Instant;

/**
 * Records security events (logins, password changes...) in MongoDB.
 * Writing the audit log must never break the action itself, so failures are logged and swallowed.
 */
@Slf4j
@Service
public class AuditService {

    private final AuditEventRepository repository;

    public AuditService(AuditEventRepository repository) {
        this.repository = repository;
    }

    public void record(Long userId, String email, AuditAction action, String details) {
        try {
            AuditEvent event = new AuditEvent();
            event.setUserId(userId);
            event.setEmail(email);
            event.setAction(action);
            event.setDetails(details);
            event.setTimestamp(Instant.now());
            currentRequest().ifPresent(request -> {
                // getRemoteAddr is the direct client. Behind a reverse proxy you'd read
                // X-Forwarded-For, but only from a proxy you trust (it's easy to fake).
                event.setIpAddress(request.getRemoteAddr());
                String agent = request.getHeader("User-Agent");
                event.setUserAgent(agent == null ? null : agent.substring(0, Math.min(agent.length(), 200)));
            });
            repository.save(event);
        } catch (Exception e) {
            log.warn("Could not write audit event {} for {}: {}", action, email, e.getMessage());
        }
    }

    public PageResponse<AuditEventResponse> forUser(Long userId, Pageable pageable) {
        return PageResponse.from(repository.findByUserIdOrderByTimestampDesc(userId, pageable), AuditEventResponse::from);
    }

    public PageResponse<AuditEventResponse> all(Long userId, Pageable pageable) {
        return userId != null ? forUser(userId, pageable)
                : PageResponse.from(repository.findAllByOrderByTimestampDesc(pageable), AuditEventResponse::from);
    }

    /** The HTTP request of the current thread, if any (not in scheduled jobs or async threads). */
    private static java.util.Optional<HttpServletRequest> currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return java.util.Optional.of(attributes.getRequest());
        }
        return java.util.Optional.empty();
    }

    public record AuditEventResponse(String id, Long userId, String email, AuditAction action, String ipAddress,
                                     String userAgent, String details, Instant timestamp) {
        static AuditEventResponse from(AuditEvent e) {
            return new AuditEventResponse(e.getId(), e.getUserId(), e.getEmail(), e.getAction(), e.getIpAddress(),
                    e.getUserAgent(), e.getDetails(), e.getTimestamp());
        }
    }
}
