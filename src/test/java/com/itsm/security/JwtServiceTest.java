package com.itsm.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import io.jsonwebtoken.ExpiredJwtException;

import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String TEST_SECRET = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
    private static final Instant ISSUED_AT = Instant.parse("2026-10-14T12:00:00Z");

    @Test
    void issuesSignedTokenForUsernameAndValidatesItsSubject() {
        JwtService service = new JwtService(TEST_SECRET, 3600, fixedClock(ISSUED_AT));
        String token = service.issueToken("requester");

        assertThat(service.extractSubject(token)).isEqualTo("requester");
        assertThat(service.isValidForSubject(token, "requester")).isTrue();
        assertThat(service.isValidForSubject(token, "other")).isFalse();
    }

    @Test
    void rejectsExpiredAndTamperedTokens() {
        JwtService issuer = new JwtService(TEST_SECRET, 1, fixedClock(ISSUED_AT));
        String token = issuer.issueToken("requester");
        JwtService laterVerifier = new JwtService(
            TEST_SECRET,
            3600,
            fixedClock(ISSUED_AT.plusSeconds(2))
        );

        assertThatThrownBy(() -> laterVerifier.extractSubject(token)).isInstanceOf(ExpiredJwtException.class);
        assertThatThrownBy(() -> laterVerifier.extractSubject(token + "tampered"))
            .isInstanceOf(RuntimeException.class);
    }

    @Test
    void rejectsWeakOrMissingSigningSecrets() {
        assertThatThrownBy(() -> new JwtService("", 3600, fixedClock(ISSUED_AT)))
            .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new JwtService("AQIDBA==", 3600, fixedClock(ISSUED_AT)))
            .isInstanceOf(IllegalArgumentException.class);
    }

    private Clock fixedClock(Instant instant) {
        return Clock.fixed(instant, ZoneOffset.UTC);
    }
}
