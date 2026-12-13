package com.github.uiautomator2.stub;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Checks the bearer token on every request when the server was started with one.
 * <p>
 * Without a token the server only listens on loopback, so only adb forwarding reaches it (the stock setup).
 * With a token it listens on all interfaces and every request must carry {@code Authorization: Bearer <token>}.
 */
public class AccessGuard {
    private static final String BEARER_PREFIX = "Bearer ";
    private final byte[] token;

    public AccessGuard(String token) {
        if (token == null || token.length() < 32) {
            throw new IllegalArgumentException("token must be at least 32 characters");
        }
        this.token = token.getBytes(StandardCharsets.UTF_8);
    }

    public boolean allows(String authorizationHeader) {
        if (authorizationHeader == null || !authorizationHeader.startsWith(BEARER_PREFIX)) {
            return false;
        }
        byte[] given = authorizationHeader.substring(BEARER_PREFIX.length()).trim().getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(given, token);
    }
}
