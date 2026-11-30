package com.expensetracker.audit;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * A MongoDB document (not a JPA entity): stored as JSON-like BSON in the
 * "audit_events" collection. No schema migrations needed; documents can
 * gain fields over time.
 * <p>
 * TTL index: MongoDB deletes each event automatically one year after its timestamp.
 */
@Getter
@Setter
@NoArgsConstructor
@Document("audit_events")
@CompoundIndex(name = "user_time", def = "{'userId': 1, 'timestamp': -1}")
public class AuditEvent {

    @Id
    private String id;          // MongoDB ObjectId, generated on insert

    private Long userId;        // null when the email doesn't belong to an account
    private String email;
    private AuditAction action;
    private String ipAddress;
    private String userAgent;
    private String details;

    @Indexed(name = "ttl_timestamp", expireAfter = "365d")
    private Instant timestamp;
}
