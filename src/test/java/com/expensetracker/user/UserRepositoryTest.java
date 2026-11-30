package com.expensetracker.user;

import com.expensetracker.config.JpaAuditingConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Repository "slice" test: starts only JPA + Flyway (no web layer, no security).
 * Each test runs in a transaction that is rolled back afterwards,
 * so the test database stays clean.
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE) // use our PostgreSQL, not an in-memory DB
@ActiveProfiles("test")
@Import(JpaAuditingConfig.class) // fills createdAt / updatedAt
class UserRepositoryTest {

    @Autowired
    UserRepository userRepository;

    @Test
    void findsUserByEmailIgnoringCase() {
        userRepository.save(new User("Ana Silva", "ana@example.com", "hash"));

        assertThat(userRepository.findByEmail("ANA@Example.com"))
                .hasValueSatisfying(u -> assertThat(u.getFullName()).isEqualTo("Ana Silva"));
        assertThat(userRepository.existsByEmail("Ana@example.com")).isTrue();
        assertThat(userRepository.existsByEmail("bob@example.com")).isFalse();
    }

    @Test
    void savingSetsIdAuditFieldsAndDefaults() {
        User saved = userRepository.saveAndFlush(new User("Bob", "bob@example.com", "hash"));

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getVersion()).isZero();
        assertThat(saved.getRole()).isEqualTo(Role.USER);
        assertThat(saved.isEnabled()).isTrue();
    }
}