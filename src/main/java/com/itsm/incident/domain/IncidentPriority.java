package com.itsm.incident.domain;

import java.time.Duration;

public enum IncidentPriority {
    CRITICAL(Duration.ofHours(1)),
    HIGH(Duration.ofHours(4)),
    MEDIUM(Duration.ofHours(8)),
    LOW(Duration.ofHours(24));

    private final Duration slaDuration;

    IncidentPriority(Duration slaDuration) {
        this.slaDuration = slaDuration;
    }

    public Duration slaDuration() {
        return slaDuration;
    }
}
