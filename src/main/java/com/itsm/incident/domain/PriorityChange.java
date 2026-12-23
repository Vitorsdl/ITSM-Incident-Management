package com.itsm.incident.domain;

import java.time.Instant;
import java.util.Objects;

public record PriorityChange(
    IncidentPriority previousPriority,
    IncidentPriority newPriority,
    Instant changedAt,
    Instant previousDueAt,
    Instant newDueAt
) {

    public PriorityChange {
        Objects.requireNonNull(previousPriority, "previousPriority is required");
        Objects.requireNonNull(newPriority, "newPriority is required");
        Objects.requireNonNull(changedAt, "changedAt is required");
        Objects.requireNonNull(previousDueAt, "previousDueAt is required");
        Objects.requireNonNull(newDueAt, "newDueAt is required");
    }
}
