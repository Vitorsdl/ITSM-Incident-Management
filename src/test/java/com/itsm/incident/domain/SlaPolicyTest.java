package com.itsm.incident.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class SlaPolicyTest {

    private static final Instant START = Instant.parse("2026-10-14T10:00:00Z");

    @Test
    void startsSlaUsingTheConfiguredPriorityDuration() {
        SlaPolicy policy = policyAt(START);

        assertThat(policy.start(IncidentPriority.MEDIUM).dueAt())
            .isEqualTo(Instant.parse("2026-10-14T18:00:00Z"));
    }

    @Test
    void computesSlaDurationForEveryPriority() {
        assertThat(IncidentPriority.CRITICAL.slaDuration()).isEqualTo(Duration.ofHours(1));
        assertThat(IncidentPriority.HIGH.slaDuration()).isEqualTo(Duration.ofHours(4));
        assertThat(IncidentPriority.MEDIUM.slaDuration()).isEqualTo(Duration.ofHours(8));
        assertThat(IncidentPriority.LOW.slaDuration()).isEqualTo(Duration.ofHours(24));
    }

    @Test
    void alertsAtTwentyPercentRemainingButNotJustBeforeThreshold() {
        Instant dueAt = START.plus(IncidentPriority.HIGH.slaDuration());
        SlaPolicy atBoundary = policyAt(dueAt.minus(Duration.ofMinutes(48)));
        SlaPolicy beforeBoundary = policyAt(dueAt.minus(Duration.ofMinutes(48)).minusNanos(1));

        assertThat(atBoundary.isNearDue(IncidentPriority.HIGH, dueAt)).isTrue();
        assertThat(beforeBoundary.isNearDue(IncidentPriority.HIGH, dueAt)).isFalse();
    }

    @Test
    void identifiesBreachedSla() {
        SlaPolicy policy = policyAt(START.plus(Duration.ofHours(4)).plusNanos(1));

        assertThat(policy.isBreached(START.plus(Duration.ofHours(4)))).isTrue();
    }

    @Test
    void evaluatesSlaBreachAtTheHistoricalIncidentClosureTime() {
        Instant dueAt = START.plus(Duration.ofHours(8));

        assertThat(policyAt(START.plus(Duration.ofHours(30)))
            .isBreached(dueAt, dueAt)).isFalse();
        assertThat(policyAt(START.plus(Duration.ofHours(30)))
            .isBreached(dueAt, START.plus(Duration.ofHours(7)))).isFalse();
        assertThat(policyAt(START.plus(Duration.ofHours(30)))
            .isBreached(dueAt, START.plus(Duration.ofHours(9)))).isTrue();
    }

    @Test
    void changingPriorityStartsAFullNewSlaFromTheChangeInstant() {
        Instant changedAt = START.plus(Duration.ofHours(2));
        Instant previousDueAt = START.plus(Duration.ofHours(8));
        SlaPolicy policy = policyAt(changedAt);

        PriorityChange change = policy.changePriority(
            IncidentPriority.MEDIUM,
            previousDueAt,
            IncidentPriority.HIGH,
            IncidentStatus.IN_PROGRESS
        );

        assertThat(change.changedAt()).isEqualTo(changedAt);
        assertThat(change.previousDueAt()).isEqualTo(previousDueAt);
        assertThat(change.newDueAt()).isEqualTo(START.plus(Duration.ofHours(6)));
    }

    @Test
    void doesNotRecalculateSlaForClosedIncidents() {
        SlaPolicy policy = policyAt(START);

        assertThatIllegalStateException()
            .isThrownBy(() -> policy.changePriority(
                IncidentPriority.MEDIUM,
                START.plus(Duration.ofHours(8)),
                IncidentPriority.HIGH,
                IncidentStatus.CLOSED
            ));
    }

    private SlaPolicy policyAt(Instant instant) {
        return new SlaPolicy(Clock.fixed(instant, ZoneOffset.UTC));
    }
}
