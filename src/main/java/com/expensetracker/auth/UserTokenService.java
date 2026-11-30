package com.expensetracker.auth;

import com.expensetracker.common.exception.BusinessException;
import com.expensetracker.user.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** Creates and redeems single-use email tokens. */
@Service
public class UserTokenService {

    private final UserTokenRepository repository;
    private final TokenProperties properties;

    public UserTokenService(UserTokenRepository repository, TokenProperties properties) {
        this.repository = repository;
        this.properties = properties;
    }

    /** Returns the RAW token for the email link; only its hash is stored. */
    @Transactional
    public String issue(User user, TokenType type) {
        Instant now = Instant.now();
        repository.invalidateOpenTokens(user.getId(), type, now);
        String raw = SecureTokens.newToken();
        repository.save(new UserToken(user, type, SecureTokens.sha256(raw), now.plus(properties.ttlFor(type))));
        return raw;
    }

    /** Checks and uses up a token; returns its user. Wrong type, used or expired: same generic error. */
    @Transactional
    public User consume(String rawToken, TokenType type) {
        Instant now = Instant.now();
        UserToken token = repository.findByTokenHash(SecureTokens.sha256(rawToken))
                .filter(t -> t.isUsable(type, now))
                .orElseThrow(() -> new BusinessException("This link is invalid or has expired. Please request a new one."));
        token.markUsed(now);
        return token.getUser();
    }
}
