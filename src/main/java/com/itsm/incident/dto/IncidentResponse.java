package com.itsm.incident.dto;

import com.itsm.incident.domain.IncidentPriority;
import com.itsm.incident.domain.IncidentStatus;

import java.time.Instant;
import java.util.UUID;

public record IncidentResponse(
    UUID id,
    String title,
    String description,
    UUID requesterId,
    UUID categoryId,
    IncidentPriority priority,
    IncidentStatus status,
    UUID responsibleTeamId,
    UUID assignedTechnicianId,
    Instant createdAt,
    Instant updatedAt,
    Instant slaDueAt,
    boolean slaNearDue,
    boolean slaBreached,
    String solution
) {
}
