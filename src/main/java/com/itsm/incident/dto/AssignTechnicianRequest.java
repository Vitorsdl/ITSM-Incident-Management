package com.itsm.incident.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AssignTechnicianRequest(@NotNull UUID technicianId) {
}
