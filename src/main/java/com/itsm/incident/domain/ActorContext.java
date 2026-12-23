package com.itsm.incident.domain;

import java.util.Set;
import java.util.UUID;

public record ActorContext(UUID userId, UserRole role, Set<UUID> teamIds) {

    public ActorContext {
        if (userId == null || role == null) {
            throw new IllegalArgumentException("Authenticated user ID and role are required");
        }
        teamIds = teamIds == null ? Set.of() : Set.copyOf(teamIds);
    }
}
