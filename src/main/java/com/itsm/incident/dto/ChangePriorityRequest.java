package com.itsm.incident.dto;

import com.itsm.incident.domain.IncidentPriority;

import jakarta.validation.constraints.NotNull;

public record ChangePriorityRequest(@NotNull IncidentPriority priority) {
}
