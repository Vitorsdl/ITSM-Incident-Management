package com.itsm.incident.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class IncidentTransitionPolicyTest {

    private final IncidentTransitionPolicy policy = new IncidentTransitionPolicy();

    @Test
    void acceptsAllSpecifiedTransitions() {
        assertAllowed(IncidentStatus.OPEN, IncidentStatus.IN_TRIAGE, null, null);
        assertAllowed(IncidentStatus.IN_TRIAGE, IncidentStatus.IN_PROGRESS, null, null);
        assertAllowed(IncidentStatus.IN_PROGRESS, IncidentStatus.WAITING_FOR_USER, null, null);
        assertAllowed(IncidentStatus.IN_PROGRESS, IncidentStatus.RESOLVED, "Fixed", null);
        assertAllowed(IncidentStatus.WAITING_FOR_USER, IncidentStatus.IN_PROGRESS, null, null);
        assertAllowed(IncidentStatus.RESOLVED, IncidentStatus.CLOSED, null, null);
        assertAllowed(IncidentStatus.RESOLVED, IncidentStatus.IN_PROGRESS, null, "Issue returned");
    }

    @Test
    void rejectsUnlistedTransitionsIncludingReopeningClosedIncidents() {
        assertRejected(IncidentStatus.OPEN, IncidentStatus.RESOLVED, "Fixed", null);
        assertRejected(IncidentStatus.CLOSED, IncidentStatus.IN_PROGRESS, null, "Issue returned");
    }

    @Test
    void requiresSolutionToResolveAndJustificationToReopen() {
        assertInvalidRequest(IncidentStatus.IN_PROGRESS, IncidentStatus.RESOLVED, null, null);
        assertInvalidRequest(IncidentStatus.RESOLVED, IncidentStatus.IN_PROGRESS, null, " ");
    }

    private void assertAllowed(
        IncidentStatus from,
        IncidentStatus to,
        String solution,
        String justification
    ) {
        assertThatCode(() -> policy.validate(from, to, solution, justification)).doesNotThrowAnyException();
    }

    private void assertRejected(
        IncidentStatus from,
        IncidentStatus to,
        String solution,
        String justification
    ) {
        assertThatThrownBy(() -> policy.validate(from, to, solution, justification))
            .isInstanceOf(InvalidIncidentTransitionException.class);
    }

    private void assertInvalidRequest(
        IncidentStatus from,
        IncidentStatus to,
        String solution,
        String justification
    ) {
        assertThatThrownBy(() -> policy.validate(from, to, solution, justification))
            .isInstanceOf(InvalidIncidentRequestException.class);
    }
}
