package com.itsm.security;

import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Objects;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final long expirationSeconds;
    private final Clock clock;

    public JwtService(
        @Value("${app.security.jwt.secret-base64}") String secretBase64,
        @Value("${app.security.jwt.expiration-seconds:3600}") long expirationSeconds,
        Clock clock
    ) {
        if (secretBase64 == null || secretBase64.isBlank()) {
            throw new IllegalStateException("JWT_SECRET_BASE64 must be configured");
        }
        if (expirationSeconds <= 0) {
            throw new IllegalArgumentException("JWT expiration must be a positive number of seconds");
        }
        byte[] keyBytes;
        try {
            keyBytes = Base64.getDecoder().decode(secretBase64);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("JWT secret must be valid Base64", exception);
        }
        if (keyBytes.length < 32) {
            throw new IllegalArgumentException("JWT secret must contain at least 256 bits");
        }
        this.signingKey = new SecretKeySpec(keyBytes, "HmacSHA256");
        this.expirationSeconds = expirationSeconds;
        this.clock = Objects.requireNonNull(clock, "clock is required");
    }

    public String issueToken(String username) {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username is required for a JWT subject");
        }
        Instant issuedAt = clock.instant();
        Instant expiresAt = issuedAt.plusSeconds(expirationSeconds);
        return Jwts.builder()
            .subject(username)
            .issuedAt(Date.from(issuedAt))
            .expiration(Date.from(expiresAt))
            .signWith(signingKey)
            .compact();
    }

    public long expirationSeconds() {
        return expirationSeconds;
    }

    public String extractSubject(String token) throws JwtException {
        return parseClaims(token).getSubject();
    }

    public boolean isValidForSubject(String token, String expectedSubject) {
        return expectedSubject != null && expectedSubject.equals(extractSubject(token));
    }

    private Claims parseClaims(String token) throws JwtException {
        return Jwts.parser()
            .verifyWith(signingKey)
            .clock(() -> Date.from(clock.instant()))
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }
}
