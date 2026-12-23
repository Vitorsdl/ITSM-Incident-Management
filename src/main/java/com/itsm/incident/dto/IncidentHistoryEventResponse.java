package com.itsm.incident.dto;

import com.itsm.incident.domain.IncidentHistoryEventType;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record IncidentHistoryEventResponse(
    UUID id,
    UUID incidentId,
    IncidentHistoryEventType type,
    UUID authorId,
    Instant occurredAt,
    Map<String, String> previousValues,
    Map<String, String> newValues,
    String justification
) {
    public IncidentHistoryEventResponse {
        previousValues = previousValues == null ? Map.of() : Map.copyOf(previousValues);
        newValues = newValues == null ? Map.of() : Map.copyOf(newValues);
    }
}
