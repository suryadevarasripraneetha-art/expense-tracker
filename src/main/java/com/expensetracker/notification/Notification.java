package com.expensetracker.notification;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * An in-app notification ("bell" icon), stored in MongoDB's "notifications" collection.
 * Deleted automatically 180 days after creation (TTL index).
 */
@Getter
@Setter
@NoArgsConstructor
@Document("notifications")
@CompoundIndexes({
        @CompoundIndex(name = "user_created", def = "{'userId': 1, 'createdAt': -1}"),  // "my latest notifications"
        @CompoundIndex(name = "user_dedup", def = "{'userId': 1, 'dedupKey': 1}")       // "already told them?"
})
public class Notification {

    @Id
    private String id;

    private Long userId;
    private NotificationType type;
    private String title;
    private String message;
    private boolean read;

    /** Same key = same event, notify only once (e.g. "budget 5 exceeded in Nov 2026"). Null = always notify. */
    private String dedupKey;

    @Indexed(name = "ttl_created", expireAfter = "180d")
    private Instant createdAt;
}
