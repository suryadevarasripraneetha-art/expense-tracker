package com.expensetracker.notification;

import com.expensetracker.common.exception.ResourceNotFoundException;
import com.expensetracker.common.web.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class NotificationService {

    private final NotificationRepository repository;
    private final MongoTemplate mongoTemplate;

    public NotificationService(NotificationRepository repository, MongoTemplate mongoTemplate) {
        this.repository = repository;
        this.mongoTemplate = mongoTemplate;
    }

    /** Creates a notification. Returns false (and creates nothing) if this dedupKey was already used. */
    public boolean notify(Long userId, NotificationType type, String title, String message, String dedupKey) {
        if (dedupKey != null && repository.existsByUserIdAndDedupKey(userId, dedupKey)) {
            return false;
        }
        Notification n = new Notification();
        n.setUserId(userId);
        n.setType(type);
        n.setTitle(title);
        n.setMessage(message);
        n.setDedupKey(dedupKey);
        n.setCreatedAt(Instant.now());
        repository.save(n);
        return true;
    }

    public PageResponse<NotificationResponse> list(Long userId, boolean unreadOnly, Pageable pageable) {
        var page = unreadOnly
                ? repository.findByUserIdAndReadFalseOrderByCreatedAtDesc(userId, pageable)
                : repository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        return PageResponse.from(page, NotificationResponse::from);
    }

    public long unreadCount(Long userId) {
        return repository.countByUserIdAndReadFalse(userId);
    }

    public void markRead(Long userId, String id) {
        Notification n = owned(userId, id);
        n.setRead(true);
        repository.save(n);
    }

    /**
     * One "updateMany" command in MongoDB instead of loading and saving every document.
     * MongoTemplate is the lower-level API next to repositories (like JdbcTemplate for SQL).
     */
    public long markAllRead(Long userId) {
        Query query = Query.query(Criteria.where("userId").is(userId).and("read").is(false));
        return mongoTemplate.updateMulti(query, Update.update("read", true), Notification.class).getModifiedCount();
    }

    public void delete(Long userId, String id) {
        repository.delete(owned(userId, id));
    }

    private Notification owned(Long userId, String id) {
        return repository.findByIdAndUserId(id, userId).orElseThrow(() -> new ResourceNotFoundException("Notification", id));
    }

    public record NotificationResponse(String id, NotificationType type, String title, String message,
                                       boolean read, Instant createdAt) {
        static NotificationResponse from(Notification n) {
            return new NotificationResponse(n.getId(), n.getType(), n.getTitle(), n.getMessage(), n.isRead(), n.getCreatedAt());
        }
    }
}
