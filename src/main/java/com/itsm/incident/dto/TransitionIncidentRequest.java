package com.itsm.incident.dto;

import com.itsm.incident.domain.IncidentStatus;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TransitionIncidentRequest(
    @NotNull IncidentStatus targetStatus,
    @Size(max = 2_000) String solution,
    @Size(max = 2_000) String justification
) {
}
