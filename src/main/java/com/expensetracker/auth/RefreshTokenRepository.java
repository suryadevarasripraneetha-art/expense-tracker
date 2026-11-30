package com.expensetracker.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    /** "join fetch" loads the user in the same query, so it's usable after the transaction ends. */
    @Query("select t from RefreshToken t join fetch t.user where t.tokenHash = :hash")
    Optional<RefreshToken> findByTokenHash(@Param("hash") String hash);

    /**
     * Bulk update: one SQL statement for all of a user's active tokens.
     * Note: bulk JPQL updates skip entity callbacks, so updatedAt is set here by hand.
     */
    @Modifying
    @Query("""
            update RefreshToken t
               set t.revokedAt = :now, t.updatedAt = :now
             where t.user.id = :userId and t.revokedAt is null
            """)
    int revokeAllForUser(@Param("userId") Long userId, @Param("now") Instant now);
}
