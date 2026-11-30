package com.expensetracker.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

/** Same Spring Data idea as JPA repositories, but for MongoDB collections. */
public interface AuditEventRepository extends MongoRepository<AuditEvent, String> {

    Page<AuditEvent> findByUserIdOrderByTimestampDesc(Long userId, Pageable pageable);

    Page<AuditEvent> findAllByOrderByTimestampDesc(Pageable pageable);
}
