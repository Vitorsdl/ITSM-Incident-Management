package com.itsm.incident.domain;

import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

@Component
public class IncidentTransitionPolicy {

    private static final Map<IncidentStatus, Set<IncidentStatus>> ALLOWED_TRANSITIONS = Map.of(
        IncidentStatus.OPEN, Set.of(IncidentStatus.IN_TRIAGE),
        IncidentStatus.IN_TRIAGE, Set.of(IncidentStatus.IN_PROGRESS),
        IncidentStatus.IN_PROGRESS, Set.of(IncidentStatus.WAITING_FOR_USER, IncidentStatus.RESOLVED),
        IncidentStatus.WAITING_FOR_USER, Set.of(IncidentStatus.IN_PROGRESS),
        IncidentStatus.RESOLVED, Set.of(IncidentStatus.CLOSED, IncidentStatus.IN_PROGRESS),
        IncidentStatus.CLOSED, Set.of()
    );

    public void validate(IncidentStatus current, IncidentStatus target, String solution, String justification) {
        if (current == null || target == null) {
            throw new InvalidIncidentRequestException("Current and target statuses are required");
        }

        if (!ALLOWED_TRANSITIONS.getOrDefault(current, Set.of()).contains(target)) {
            throw new InvalidIncidentTransitionException(
                "Transition from %s to %s is not allowed".formatted(current, target)
            );
        }

        if (target == IncidentStatus.RESOLVED && isBlank(solution)) {
            throw new InvalidIncidentRequestException("A solution description is required to resolve an incident");
        }

        if (current == IncidentStatus.RESOLVED
            && target == IncidentStatus.IN_PROGRESS
            && isBlank(justification)) {
            throw new InvalidIncidentRequestException("A justification is required to reopen an incident");
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
