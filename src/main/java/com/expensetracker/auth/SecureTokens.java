package com.expensetracker.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Random, unguessable tokens (refresh tokens, email links) and their hashes.
 * The raw token goes to the user; only the SHA-256 hash is stored.
 */
public final class SecureTokens {

    private static final int TOKEN_BYTES = 32; // 256 random bits
    private static final SecureRandom RANDOM = new SecureRandom();

    private SecureTokens() {
    }

    /** URL-safe Base64 (no + / =), so it can go straight into a link. */
    public static String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** SHA-256 is fine here: the token has 256 random bits, so there is nothing to brute-force. */
    public static String sha256(String raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
