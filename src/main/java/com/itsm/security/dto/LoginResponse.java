package com.itsm.security.dto;

import com.itsm.incident.domain.UserRole;

import java.util.UUID;

public record LoginResponse(
    String accessToken,
    String tokenType,
    long expiresInSeconds,
    UUID userId,
    String username,
    UserRole role
) {
}
