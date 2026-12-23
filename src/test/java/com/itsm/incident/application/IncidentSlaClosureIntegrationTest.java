package com.itsm.incident.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.itsm.incident.domain.ActorContext;
import com.itsm.incident.domain.IncidentStatus;
import com.itsm.incident.domain.UserRole;
import com.itsm.incident.dto.AssignTechnicianRequest;
import com.itsm.incident.dto.CreateIncidentRequest;
import com.itsm.incident.dto.IncidentResponse;
import com.itsm.incident.dto.TransitionIncidentRequest;
import com.itsm.incident.persistence.entity.IncidentCategory;
import com.itsm.incident.persistence.entity.IncidentUser;
import com.itsm.incident.persistence.entity.Team;
import com.itsm.incident.persistence.repository.IncidentCategoryRepository;
import com.itsm.incident.persistence.repository.IncidentUserRepository;
import com.itsm.incident.persistence.repository.TeamRepository;

import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class IncidentSlaClosureIntegrationTest {

    private static final Instant START = Instant.parse("2026-10-20T12:00:00Z");

    @Autowired
    private IncidentApplicationService incidentService;

    @Autowired
    private IncidentUserRepository userRepository;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private IncidentCategoryRepository categoryRepository;

    @MockBean
    private Clock clock;

    private IncidentUser requester;
    private IncidentUser technician;
    private Team team;
    private IncidentCategory category;
    private ActorContext requesterContext;
    private ActorContext technicianContext;

    @BeforeEach
    void createActorsAndCategory() {
        when(clock.instant()).thenReturn(START);
        team = teamRepository.save(new Team(UUID.randomUUID(), "SLA closure team", true));
        requester = saveUser("sla-requester", UserRole.USER);
        technician = new IncidentUser(
            UUID.randomUUID(),
            "sla-technician",
            "sla-technician@example.test",
            "SLA Technician",
            "not-a-real-password",
            UserRole.TECHNICIAN,
            true
        );
        technician.addTeam(team);
        technician = userRepository.save(technician);
        category = categoryRepository.save(new IncidentCategory(
            UUID.randomUUID(),
            "SLA closure category",
            true,
            team
        ));
        requesterContext = new ActorContext(requester.getId(), UserRole.USER, null);
        technicianContext = new ActorContext(
            technician.getId(),
            UserRole.TECHNICIAN,
            Set.of(team.getId())
        );
    }

    @Test
    void keepsSlaBreachStateAtClosureInsteadOfReevaluatingClosedIncidentsLater() {
        IncidentResponse closedBeforeDue = closeIncidentAt(START.plusSeconds(7 * 60 * 60L));
        IncidentResponse closedExactlyAtDue = closeIncidentAt(START.plusSeconds(8 * 60 * 60L));
        IncidentResponse closedAfterDue = closeIncidentAt(START.plusSeconds(9 * 60 * 60L));

        when(clock.instant()).thenReturn(START.plusSeconds(48 * 60 * 60L));

        IncidentResponse stillWithinSla = incidentService.getIncident(closedBeforeDue.id(), requesterContext);
        IncidentResponse exactlyOnTime = incidentService.getIncident(closedExactlyAtDue.id(), requesterContext);
        IncidentResponse previouslyBreached = incidentService.getIncident(closedAfterDue.id(), requesterContext);

        assertThat(stillWithinSla.status()).isEqualTo(IncidentStatus.CLOSED);
        assertThat(stillWithinSla.slaNearDue()).isFalse();
        assertThat(stillWithinSla.slaBreached()).isFalse();
        assertThat(exactlyOnTime.status()).isEqualTo(IncidentStatus.CLOSED);
        assertThat(exactlyOnTime.slaNearDue()).isFalse();
        assertThat(exactlyOnTime.slaBreached()).isFalse();
        assertThat(previouslyBreached.status()).isEqualTo(IncidentStatus.CLOSED);
        assertThat(previouslyBreached.slaNearDue()).isFalse();
        assertThat(previouslyBreached.slaBreached()).isTrue();
    }

    private IncidentResponse closeIncidentAt(Instant closedAt) {
        when(clock.instant()).thenReturn(START);
        IncidentResponse incident = incidentService.openIncident(
            new CreateIncidentRequest("SLA closure", "Verify SLA state when the incident is closed", category.getId()),
            requesterContext
        );
        incidentService.assignTechnician(
            incident.id(),
            new AssignTechnicianRequest(technician.getId()),
            technicianContext
        );
        when(clock.instant()).thenReturn(START.plusSeconds(60));
        incidentService.transitionIncident(
            incident.id(),
            new TransitionIncidentRequest(IncidentStatus.IN_TRIAGE, null, null),
            technicianContext
        );
        when(clock.instant()).thenReturn(START.plusSeconds(120));
        incidentService.transitionIncident(
            incident.id(),
            new TransitionIncidentRequest(IncidentStatus.IN_PROGRESS, null, null),
            technicianContext
        );
        when(clock.instant()).thenReturn(START.plusSeconds(180));
        incidentService.transitionIncident(
            incident.id(),
            new TransitionIncidentRequest(IncidentStatus.RESOLVED, "Service restored", null),
            technicianContext
        );
        when(clock.instant()).thenReturn(closedAt);
        return incidentService.transitionIncident(
            incident.id(),
            new TransitionIncidentRequest(IncidentStatus.CLOSED, null, null),
            technicianContext
        );
    }

    private IncidentUser saveUser(String username, UserRole role) {
        return userRepository.save(new IncidentUser(
            UUID.randomUUID(),
            username + "-" + UUID.randomUUID(),
            username + "-" + UUID.randomUUID() + "@example.test",
            username,
            "not-a-real-password",
            role,
            true
        ));
    }
}
