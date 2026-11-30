package com.expensetracker.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Replaces the real mail sender in tests. Spring Boot's mail auto-configuration
 * only creates a JavaMailSender if none exists (@ConditionalOnMissingBean), so ours wins.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestMailConfig {

    @Bean
    TestMailbox javaMailSender() {
        return new TestMailbox();
    }
}
