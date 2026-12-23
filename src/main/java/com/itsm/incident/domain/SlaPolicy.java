package com.itsm.incident.domain;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class SlaPolicy {

    private static final int ALERT_PERCENTAGE = 20;

    private final Clock clock;

    @Autowired
    public SlaPolicy(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock is required");
    }

    public SlaSnapshot start(IncidentPriority priority) {
        Objects.requireNonNull(priority, "priority is required");
        return start(priority, clock.instant());
    }

    public SlaSnapshot start(IncidentPriority priority, Instant startedAt) {
        Objects.requireNonNull(priority, "priority is required");
        Objects.requireNonNull(startedAt, "startedAt is required");
        return new SlaSnapshot(priority, startedAt, startedAt.plus(priority.slaDuration()));
    }

    public PriorityChange changePriority(
        IncidentPriority currentPriority,
        Instant currentDueAt,
        IncidentPriority newPriority,
        IncidentStatus status
    ) {
        Objects.requireNonNull(currentPriority, "currentPriority is required");
        Objects.requireNonNull(currentDueAt, "currentDueAt is required");
        Objects.requireNonNull(newPriority, "newPriority is required");
        Objects.requireNonNull(status, "status is required");

        if (status == IncidentStatus.CLOSED) {
            throw new IllegalStateException("The SLA of a closed incident cannot be recalculated");
        }

        Instant changedAt = clock.instant();
        return new PriorityChange(
            currentPriority,
            newPriority,
            changedAt,
            currentDueAt,
            changedAt.plus(newPriority.slaDuration())
        );
    }

    public boolean isNearDue(IncidentPriority priority, Instant dueAt) {
        Objects.requireNonNull(priority, "priority is required");
        Objects.requireNonNull(dueAt, "dueAt is required");

        Instant now = clock.instant();
        if (now.isAfter(dueAt)) {
            return false;
        }

        Duration remaining = Duration.between(now, dueAt);
        Duration threshold = priority.slaDuration().multipliedBy(ALERT_PERCENTAGE).dividedBy(100);
        return remaining.compareTo(threshold) <= 0;
    }

    public boolean isBreached(Instant dueAt) {
        return isBreached(dueAt, clock.instant());
    }

    public boolean isBreached(Instant dueAt, Instant evaluatedAt) {
        Objects.requireNonNull(dueAt, "dueAt is required");
        Objects.requireNonNull(evaluatedAt, "evaluatedAt is required");
        return evaluatedAt.isAfter(dueAt);
    }

}
