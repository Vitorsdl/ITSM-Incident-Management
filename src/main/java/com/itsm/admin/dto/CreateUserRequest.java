package com.itsm.admin.dto;

import com.itsm.incident.domain.UserRole;

import java.util.Set;
import java.util.UUID;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
    @NotBlank @Size(max = 80) String username,
    @NotBlank @Email @Size(max = 254) String email,
    @NotBlank @Size(max = 160) String displayName,
    @NotBlank @Size(min = 12, max = 72) String password,
    @NotNull UserRole role,
    @Size(max = 50) Set<UUID> teamIds
) {
    public CreateUserRequest {
        teamIds = teamIds == null ? Set.of() : Set.copyOf(teamIds);
    }
}
