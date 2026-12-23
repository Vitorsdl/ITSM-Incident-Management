package com.itsm.admin.dto;

import com.itsm.incident.domain.UserRole;

import java.util.Set;
import java.util.UUID;

public record UserResponse(
    UUID id,
    String username,
    String email,
    String displayName,
    UserRole role,
    boolean active,
    Set<UUID> teamIds
) {
    public UserResponse {
        teamIds = Set.copyOf(teamIds);
    }
}
