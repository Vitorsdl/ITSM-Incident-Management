package com.itsm.incident.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.itsm.incident.domain.ActorContext;
import com.itsm.incident.domain.IncidentHistoryEventType;
import com.itsm.incident.domain.IncidentPriority;
import com.itsm.incident.domain.IncidentStatus;
import com.itsm.incident.domain.UserRole;
import com.itsm.incident.dto.AssignTechnicianRequest;
import com.itsm.incident.dto.ChangePriorityRequest;
import com.itsm.incident.dto.ChangeResponsibleTeamRequest;
import com.itsm.incident.dto.CreateIncidentRequest;
import com.itsm.incident.dto.IncidentResponse;
import com.itsm.incident.dto.TransitionIncidentRequest;
import com.itsm.incident.persistence.entity.IncidentCategory;
import com.itsm.incident.persistence.entity.IncidentHistoryEvent;
import com.itsm.incident.persistence.entity.IncidentUser;
import com.itsm.incident.persistence.entity.Team;
import com.itsm.incident.persistence.repository.IncidentCategoryRepository;
import com.itsm.incident.persistence.repository.IncidentHistoryRepository;
import com.itsm.incident.persistence.repository.IncidentRepository;
import com.itsm.incident.persistence.repository.IncidentUserRepository;
import com.itsm.incident.persistence.repository.TeamRepository;

import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@ActiveProfiles("integration")
@Testcontainers
class IncidentApplicationServiceIntegrationTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void registerDatabaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private IncidentApplicationService incidentService;

    @Autowired
    private IncidentRepository incidentRepository;

    @Autowired
    private IncidentUserRepository userRepository;

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private IncidentCategoryRepository categoryRepository;

    @Autowired
    private IncidentHistoryRepository historyRepository;

    @SpyBean
    private IncidentHistoryRepository historyRepositorySpy;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private IncidentUser requester;
    private Team team;
    private IncidentCategory category;
    private ActorContext requesterContext;

    @BeforeEach
    void prepareDatabase() {
        historyRepository.deleteAll();
        incidentRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();
        teamRepository.deleteAll();

        team = teamRepository.save(new Team(UUID.randomUUID(), "Workplace Support", true));
        requester = userRepository.save(new IncidentUser(
            UUID.randomUUID(),
            "requester",
            "requester@example.test",
            "Requester",
            "not-a-real-password",
            UserRole.USER,
            true
        ));
        category = categoryRepository.save(new IncidentCategory(
            UUID.randomUUID(),
            "Workstation",
            true,
            team
        ));
        requesterContext = new ActorContext(requester.getId(), UserRole.USER, null);
    }

    @Test
    void opensIncidentWithCategoryTeamAndSystemCalculatedInitialValues() {
        IncidentResponse response = incidentService.openIncident(
            new CreateIncidentRequest("Cannot connect", "The workstation cannot connect", category.getId()),
            requesterContext
        );

        assertThat(response.status()).isEqualTo(IncidentStatus.OPEN);
        assertThat(response.priority()).isEqualTo(IncidentPriority.MEDIUM);
        assertThat(response.responsibleTeamId()).isEqualTo(team.getId());
        assertThat(response.requesterId()).isEqualTo(requester.getId());
        assertThat(response.slaDueAt()).isEqualTo(response.createdAt().plusSeconds(8 * 60 * 60));
        assertThat(historyRepository.findByIncident_IdOrderByOccurredAtDesc(
            response.id(),
            org.springframework.data.domain.PageRequest.of(0, 10)
        ).getContent()).hasSize(1);
    }

    @Test
    void rollsBackIncidentWhenRequiredHistoryWriteFails() {
        doThrow(new IllegalStateException("history write failed"))
            .when(historyRepositorySpy)
            .save(any(IncidentHistoryEvent.class));

        assertThrows(
            IllegalStateException.class,
            () -> incidentService.openIncident(
                new CreateIncidentRequest("Cannot connect", "The workstation cannot connect", category.getId()),
                requesterContext
            )
        );

        assertThat(incidentRepository.count()).isZero();
    }

    @Test
    void hidesAnotherRequestersIncident() {
        IncidentResponse response = incidentService.openIncident(
            new CreateIncidentRequest("Cannot connect", "The workstation cannot connect", category.getId()),
            requesterContext
        );
        IncidentUser otherRequester = userRepository.save(new IncidentUser(
            UUID.randomUUID(),
            "other",
            "other@example.test",
            "Other",
            "not-a-real-password",
            UserRole.USER,
            true
        ));

        assertThatThrownBy(() -> incidentService.getIncident(
            response.id(),
            new ActorContext(otherRequester.getId(), UserRole.USER, null)
        )).isInstanceOf(IncidentNotFoundException.class);
    }

    @Test
    void assignsTechnicianAndRecordsPermittedStatusTransitions() {
        IncidentUser technician = userRepository.save(new IncidentUser(
            UUID.randomUUID(),
            "tech",
            "tech@example.test",
            "Technician",
            "not-a-real-password",
            UserRole.TECHNICIAN,
            true
        ));
        technician.addTeam(team);
        technician = userRepository.save(technician);
        IncidentResponse opened = incidentService.openIncident(
            new CreateIncidentRequest("Cannot connect", "The workstation cannot connect", category.getId()),
            requesterContext
        );
        ActorContext technicianContext = new ActorContext(
            technician.getId(),
            UserRole.TECHNICIAN,
            java.util.Set.of(team.getId())
        );

        IncidentResponse assigned = incidentService.assignTechnician(
            opened.id(),
            new AssignTechnicianRequest(technician.getId()),
            technicianContext
        );
        incidentService.transitionIncident(
            opened.id(),
            new TransitionIncidentRequest(IncidentStatus.IN_TRIAGE, null, null),
            technicianContext
        );
        incidentService.transitionIncident(
            opened.id(),
            new TransitionIncidentRequest(IncidentStatus.IN_PROGRESS, null, null),
            technicianContext
        );
        IncidentResponse resolved = incidentService.transitionIncident(
            opened.id(),
            new TransitionIncidentRequest(IncidentStatus.RESOLVED, "Replaced network adapter", null),
            technicianContext
        );

        assertThat(assigned.assignedTechnicianId()).isEqualTo(technician.getId());
        assertThat(resolved.status()).isEqualTo(IncidentStatus.RESOLVED);
        assertThat(resolved.solution()).isEqualTo("Replaced network adapter");
        assertThat(historyRepository.findByIncident_IdOrderByOccurredAtDesc(
            opened.id(),
            org.springframework.data.domain.PageRequest.of(0, 20)
        ).getContent())
            .extracting(IncidentHistoryEvent::getType)
            .contains(
                IncidentHistoryEventType.TECHNICIAN_ASSIGNED,
                IncidentHistoryEventType.INCIDENT_RESOLVED
            );
    }

    @Test
    void requiresExplicitTechnicianRemovalWhenTransferringTeams() {
        IncidentUser technician = new IncidentUser(
            UUID.randomUUID(),
            "assigned-tech",
            "assigned-tech@example.test",
            "Assigned Technician",
            "not-a-real-password",
            UserRole.TECHNICIAN,
            true
        );
        technician.addTeam(team);
        technician = userRepository.save(technician);
        IncidentUser manager = userRepository.save(new IncidentUser(
            UUID.randomUUID(),
            "manager",
            "manager@example.test",
            "Manager",
            "not-a-real-password",
            UserRole.MANAGER,
            true
        ));
        Team otherTeam = teamRepository.save(new Team(UUID.randomUUID(), "Platform", true));
        IncidentResponse opened = incidentService.openIncident(
            new CreateIncidentRequest("Cannot connect", "The workstation cannot connect", category.getId()),
            requesterContext
        );
        ActorContext managerContext = new ActorContext(manager.getId(), UserRole.MANAGER, null);
        incidentService.assignTechnician(
            opened.id(),
            new AssignTechnicianRequest(technician.getId()),
            managerContext
        );

        assertThatThrownBy(() -> incidentService.changeResponsibleTeam(
            opened.id(),
            new ChangeResponsibleTeamRequest(otherTeam.getId(), null, false),
            managerContext
        )).isInstanceOf(IncidentValidationException.class);

        IncidentResponse transferred = incidentService.changeResponsibleTeam(
            opened.id(),
            new ChangeResponsibleTeamRequest(otherTeam.getId(), null, true),
            managerContext
        );

        assertThat(transferred.responsibleTeamId()).isEqualTo(otherTeam.getId());
        assertThat(transferred.assignedTechnicianId()).isNull();
    }

    @Test
    void recalculatesPriorityAndSlaTogether() {
        IncidentUser manager = userRepository.save(new IncidentUser(
            UUID.randomUUID(),
            "priority-manager",
            "priority-manager@example.test",
            "Manager",
            "not-a-real-password",
            UserRole.MANAGER,
            true
        ));
        IncidentResponse opened = incidentService.openIncident(
            new CreateIncidentRequest("Cannot connect", "The workstation cannot connect", category.getId()),
            requesterContext
        );
        java.time.Instant initialDueAt = opened.slaDueAt();

        IncidentResponse changed = incidentService.changePriority(
            opened.id(),
            new ChangePriorityRequest(IncidentPriority.HIGH),
            new ActorContext(manager.getId(), UserRole.MANAGER, null)
        );

        assertThat(changed.priority()).isEqualTo(IncidentPriority.HIGH);
        assertThat(changed.slaDueAt()).isEqualTo(changed.updatedAt().plusSeconds(4 * 60 * 60));
        assertThat(changed.slaDueAt()).isNotEqualTo(initialDueAt);
        assertThat(historyRepository.findByIncident_IdOrderByOccurredAtDesc(
            opened.id(),
            org.springframework.data.domain.PageRequest.of(0, 20)
        ).getContent())
            .extracting(IncidentHistoryEvent::getType)
            .contains(IncidentHistoryEventType.PRIORITY_CHANGED, IncidentHistoryEventType.SLA_CHANGED);
    }

    @Test
    void rejectsStaleConcurrentIncidentUpdates() {
        IncidentResponse opened = incidentService.openIncident(
            new CreateIncidentRequest("Cannot connect", "The workstation cannot connect", category.getId()),
            requesterContext
        );
        TransactionTemplate transactions = new TransactionTemplate(transactionManager);
        com.itsm.incident.persistence.entity.Incident first = transactions.execute(status -> {
            com.itsm.incident.persistence.entity.Incident loaded = incidentRepository.findById(opened.id()).orElseThrow();
            entityManager.detach(loaded);
            return loaded;
        });
        com.itsm.incident.persistence.entity.Incident stale = transactions.execute(status -> {
            com.itsm.incident.persistence.entity.Incident loaded = incidentRepository.findById(opened.id()).orElseThrow();
            entityManager.detach(loaded);
            return loaded;
        });
        assertThat(first).isNotNull();
        assertThat(stale).isNotNull();

        first.updateDetails("Updated once", null, opened.updatedAt().plusSeconds(1));
        transactions.executeWithoutResult(status -> incidentRepository.saveAndFlush(first));
        stale.updateDetails("Stale update", null, opened.updatedAt().plusSeconds(2));

        assertThatThrownBy(() -> transactions.executeWithoutResult(
            status -> incidentRepository.saveAndFlush(stale)
        )).isInstanceOf(OptimisticLockingFailureException.class);
    }
}
