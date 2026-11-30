package com.expensetracker.security;

import com.expensetracker.user.User;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

/**
 * Creates signed JWT access tokens.
 * <p>
 * A JWT is three Base64 parts: header.payload.signature. The payload ("claims")
 * says who the user is and when the token expires. The signature (HMAC-SHA256
 * with our secret key) proves the server created it and nobody changed it.
 * The payload is only encoded, NOT encrypted: never put secrets in it.
 */
@Service
public class TokenService {

    public static final String ROLE_CLAIM = "role";
    public static final String EMAIL_CLAIM = "email";

    private final JwtEncoder jwtEncoder;
    private final String issuer;
    private final Duration accessTokenTtl;

    public TokenService(JwtEncoder jwtEncoder, SecurityProperties properties) {
        this.jwtEncoder = jwtEncoder;
        this.issuer = properties.jwt().issuer();
        this.accessTokenTtl = properties.jwt().accessTokenTtl();
    }

    public record AccessToken(String value, Instant expiresAt, long expiresInSeconds) {
    }

    public AccessToken createAccessToken(User user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plus(accessTokenTtl);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)                         // "iss": who created the token
                .issuedAt(now)                          // "iat"
                .expiresAt(expiresAt)                   // "exp": rejected after this moment
                .subject(String.valueOf(user.getId()))  // "sub": the user's id
                .claim(EMAIL_CLAIM, user.getEmail())
                .claim(ROLE_CLAIM, user.getRole().name())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

        String value = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AccessToken(value, expiresAt, accessTokenTtl.toSeconds());
    }
}
