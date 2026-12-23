package com.itsm.incident.domain;

import java.time.Instant;
import java.util.Objects;

public record SlaSnapshot(IncidentPriority priority, Instant startedAt, Instant dueAt) {

    public SlaSnapshot {
        Objects.requireNonNull(priority, "priority is required");
        Objects.requireNonNull(startedAt, "startedAt is required");
        Objects.requireNonNull(dueAt, "dueAt is required");
        if (dueAt.isBefore(startedAt)) {
            throw new IllegalArgumentException("SLA due date cannot be before its start date");
        }
    }
}
