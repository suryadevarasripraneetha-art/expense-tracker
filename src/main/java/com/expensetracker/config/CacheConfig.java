package com.expensetracker.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Configuration;

/**
 * Turns on Spring's cache abstraction (@Cacheable / @CacheEvict).
 * No cache library is configured, so Spring Boot uses a simple in-memory
 * ConcurrentHashMap per cache name. Swapping in Redis or Caffeine later
 * needs no code changes, only a dependency and configuration.
 */
@Configuration
@EnableCaching
public class CacheConfig {

    /** Analysis results; cleared whenever income or expenses change. */
    public static final String ANALYSIS_CACHE = "analysis";
}
