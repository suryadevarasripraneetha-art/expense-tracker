package com.expensetracker.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface UserTokenRepository extends JpaRepository<UserToken, Long> {

    @Query("select t from UserToken t join fetch t.user where t.tokenHash = :hash")
    Optional<UserToken> findByTokenHash(@Param("hash") String hash);

    /** Requesting a new link makes older unused links of the same type stop working. */
    @Modifying
    @Query("""
            update UserToken t set t.usedAt = :now, t.updatedAt = :now
             where t.user.id = :userId and t.type = :type and t.usedAt is null
            """)
    int invalidateOpenTokens(@Param("userId") Long userId, @Param("type") TokenType type, @Param("now") Instant now);
}
