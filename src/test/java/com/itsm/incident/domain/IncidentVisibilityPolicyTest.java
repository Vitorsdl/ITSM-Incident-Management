package com.itsm.incident.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class IncidentVisibilityPolicyTest {

    private final IncidentVisibilityPolicy policy = new IncidentVisibilityPolicy();
    private final UUID requesterId = UUID.randomUUID();
    private final UUID teamId = UUID.randomUUID();
    private final UUID otherTeamId = UUID.randomUUID();

    @Test
    void limitsUserVisibilityToOwnIncidents() {
        assertThat(policy.canView(UserRole.USER, requesterId, requesterId, teamId, Set.of())).isTrue();
        assertThat(policy.canView(UserRole.USER, UUID.randomUUID(), requesterId, teamId, Set.of())).isFalse();
    }

    @Test
    void limitsTechnicianVisibilityToTheirTeams() {
        assertThat(policy.canView(UserRole.TECHNICIAN, null, requesterId, teamId, Set.of(teamId))).isTrue();
        assertThat(policy.canView(UserRole.TECHNICIAN, null, requesterId, teamId, Set.of(otherTeamId))).isFalse();
    }

    @Test
    void managersAndAdminsCanViewAllIncidentsAndOnlyTheyCanTransferTeams() {
        assertThat(policy.canView(UserRole.MANAGER, null, requesterId, teamId, Set.of())).isTrue();
        assertThat(policy.canView(UserRole.ADMIN, null, requesterId, teamId, Set.of())).isTrue();
        assertThat(policy.canChangeResponsibleTeam(UserRole.USER)).isFalse();
        assertThat(policy.canChangeResponsibleTeam(UserRole.TECHNICIAN)).isFalse();
        assertThat(policy.canChangeResponsibleTeam(UserRole.MANAGER)).isTrue();
        assertThat(policy.canChangeResponsibleTeam(UserRole.ADMIN)).isTrue();
        assertThat(policy.canAssignTechnician(UserRole.TECHNICIAN, teamId, Set.of(teamId))).isTrue();
        assertThat(policy.canAssignTechnician(UserRole.TECHNICIAN, teamId, Set.of(otherTeamId))).isFalse();
        assertThat(policy.canAssignTechnician(UserRole.USER, teamId, Set.of(teamId))).isFalse();
        assertThat(policy.canAssignTechnician(UserRole.MANAGER, teamId, Set.of())).isTrue();
        assertThat(policy.isTechnicianEligibleForTeam(UserRole.TECHNICIAN, Set.of(teamId), teamId)).isTrue();
        assertThat(policy.isTechnicianEligibleForTeam(UserRole.TECHNICIAN, Set.of(otherTeamId), teamId)).isFalse();
        assertThat(policy.isTechnicianEligibleForTeam(UserRole.USER, Set.of(teamId), teamId)).isFalse();
    }

    @Test
    void limitsConfigurationManagementToAdmins() {
        assertThat(policy.canManageConfiguration(UserRole.MANAGER)).isFalse();
        assertThat(policy.canManageConfiguration(UserRole.ADMIN)).isTrue();
    }
}
