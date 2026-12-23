package com.itsm.incident.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ChangeResponsibleTeamRequest(
    @NotNull UUID teamId,
    UUID technicianId,
    boolean removeTechnicianAssignment
) {
}
