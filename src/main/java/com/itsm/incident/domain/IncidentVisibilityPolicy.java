package com.itsm.incident.domain;

import java.util.Set;
import java.util.UUID;

import org.springframework.stereotype.Component;

@Component
public class IncidentVisibilityPolicy {

    public boolean canView(
        UserRole role,
        UUID authenticatedUserId,
        UUID requesterId,
        UUID responsibleTeamId,
        Set<UUID> authenticatedUserTeamIds
    ) {
        return switch (role) {
            case USER -> authenticatedUserId != null && authenticatedUserId.equals(requesterId);
            case TECHNICIAN -> responsibleTeamId != null
                && authenticatedUserTeamIds != null
                && authenticatedUserTeamIds.contains(responsibleTeamId);
            case MANAGER, ADMIN -> true;
        };
    }

    public boolean canChangeResponsibleTeam(UserRole role) {
        return role == UserRole.MANAGER || role == UserRole.ADMIN;
    }

    public boolean canAssignTechnician(UserRole role, UUID responsibleTeamId, Set<UUID> actorTeamIds) {
        return switch (role) {
            case TECHNICIAN -> responsibleTeamId != null
                && actorTeamIds != null
                && actorTeamIds.contains(responsibleTeamId);
            case MANAGER, ADMIN -> true;
            case USER -> false;
        };
    }

    public boolean isTechnicianEligibleForTeam(
        UserRole technicianRole,
        Set<UUID> technicianTeamIds,
        UUID responsibleTeamId
    ) {
        return technicianRole == UserRole.TECHNICIAN
            && technicianTeamIds != null
            && responsibleTeamId != null
            && technicianTeamIds.contains(responsibleTeamId);
    }

    public boolean canUpdateIncident(
        UserRole role,
        UUID authenticatedUserId,
        UUID requesterId,
        UUID responsibleTeamId,
        Set<UUID> authenticatedUserTeamIds
    ) {
        return switch (role) {
            case USER -> authenticatedUserId != null && authenticatedUserId.equals(requesterId);
            case TECHNICIAN -> responsibleTeamId != null
                && authenticatedUserTeamIds != null
                && authenticatedUserTeamIds.contains(responsibleTeamId);
            case MANAGER, ADMIN -> true;
        };
    }

    public boolean canTransitionIncident(
        UserRole role,
        UUID responsibleTeamId,
        Set<UUID> authenticatedUserTeamIds
    ) {
        return switch (role) {
            case TECHNICIAN -> responsibleTeamId != null
                && authenticatedUserTeamIds != null
                && authenticatedUserTeamIds.contains(responsibleTeamId);
            case MANAGER, ADMIN -> true;
            case USER -> false;
        };
    }

    public boolean canManageConfiguration(UserRole role) {
        return role == UserRole.ADMIN;
    }
}
