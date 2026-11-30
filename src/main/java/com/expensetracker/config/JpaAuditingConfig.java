package com.expensetracker.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Turns on Spring Data JPA auditing so {@code @CreatedDate} and
 * {@code @LastModifiedDate} in {@link com.expensetracker.common.entity.BaseEntity}
 * are filled in automatically on insert / update.
 */
@Configuration
@EnableJpaAuditing
public class JpaAuditingConfig {
}
