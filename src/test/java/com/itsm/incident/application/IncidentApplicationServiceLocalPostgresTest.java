package com.itsm.incident.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.itsm.incident.domain.ActorContext;
import com.itsm.incident.domain.IncidentHistoryEventType;
import com.itsm.incident.domain.IncidentPriority;
import com.itsm.incident.domain.IncidentStatus;
import com.itsm.incident.domain.UserRole;
import com.itsm.incident.dto.AssignTechnicianRequest;
import com.itsm.incident.dto.ChangeResponsibleTeamRequest;
import com.itsm.incident.dto.CreateIncidentRequest;
import com.itsm.incident.dto.IncidentResponse;
import com.itsm.incident.dto.IncidentSearchRequest;
import com.itsm.incident.dto.PageResponse;
import com.itsm.incident.dto.TransitionIncidentRequest;
import com.itsm.incident.persistence.entity.Incident;
import com.itsm.incident.persistence.entity.IncidentCategory;
import com.itsm.incident.persistence.entity.IncidentHistoryEvent;
import com.itsm.incident.persistence.entity.IncidentUser;
import com.itsm.incident.persistence.entity.Team;
import com.itsm.incident.persistence.repository.IncidentCategoryRepository;
import com.itsm.incident.persistence.repository.IncidentHistoryRepository;
import com.itsm.incident.persistence.repository.IncidentRepository;
import com.itsm.incident.persistence.repository.IncidentUserRepository;
import com.itsm.incident.persistence.repository.TeamRepository;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("integration")
@EnabledIfEnvironmentVariable(named = "ITSM_RUN_LOCAL_POSTGRES_TESTS", matches = "true")
class IncidentApplicationServiceLocalPostgresTest {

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
    private final Set<UUID> createdUserIds = new HashSet<>();
    private final Set<UUID> createdTeamIds = new HashSet<>();
    private final Set<UUID> createdCategoryIds = new HashSet<>();
    private final Set<UUID> createdIncidentIds = new HashSet<>();

    @BeforeEach
    void prepareDatabase() {
        String unique = UUID.randomUUID().toString();
        team = saveTeam(new Team(UUID.randomUUID(), "Local integration team " + unique, true));
        requester = saveUser(new IncidentUser(
            UUID.randomUUID(),
            "local-requester-" + unique,
            "local-requester-" + unique + "@example.test",
            "Local Requester",
            "not-a-real-password",
            UserRole.USER,
            true
        ));
        category = saveCategory(new IncidentCategory(
            UUID.randomUUID(),
            "Local integration category " + unique,
            true,
            team
        ));
        requesterContext = new ActorContext(requester.getId(), UserRole.USER, null);
    }

    @AfterEach
    void cleanDatabase() {
        var histories = createdIncidentIds.stream()
            .flatMap(id -> historyRepository.findByIncident_IdOrderByOccurredAtDesc(
                id,
                PageRequest.of(0, 100)
            ).getContent().stream())
            .toList();
        historyRepository.deleteAll(histories);
        incidentRepository.deleteAllById(createdIncidentIds);
        categoryRepository.deleteAllById(createdCategoryIds);
        userRepository.deleteAllById(createdUserIds);
        teamRepository.deleteAllById(createdTeamIds);
    }

    @Test
    void persistsIncidentAndAppendOnlyHistoryInPostgres() {
        IncidentResponse response = openIncident(
            new CreateIncidentRequest("PostgreSQL test", "Persistent incident", category.getId()),
            requesterContext
        );

        assertThat(response.status()).isEqualTo(IncidentStatus.OPEN);
        assertThat(response.priority()).isEqualTo(IncidentPriority.MEDIUM);
        assertThat(response.responsibleTeamId()).isEqualTo(team.getId());
        assertThat(historyRepository.findByIncident_IdOrderByOccurredAtDesc(
            response.id(),
            org.springframework.data.domain.PageRequest.of(0, 10)
        ).getContent())
            .extracting(IncidentHistoryEvent::getType)
            .containsExactly(IncidentHistoryEventType.INCIDENT_CREATED);
    }

    @Test
    void rollsBackPostgresIncidentWhenHistoryCannotBeWritten() {
        long incidentCountBefore = incidentRepository.count();
        doThrow(new IllegalStateException("history write failed"))
            .when(historyRepositorySpy)
            .save(any(IncidentHistoryEvent.class));

        assertThatThrownBy(() -> incidentService.openIncident(
            new CreateIncidentRequest("Rollback test", "No partial incident", category.getId()),
            requesterContext
        )).isInstanceOf(IllegalStateException.class);

        assertThat(incidentRepository.count()).isEqualTo(incidentCountBefore);
    }

    @Test
    void rejectsConcurrentStaleWriteInPostgres() {
        IncidentResponse opened = openIncident(
            new CreateIncidentRequest("Concurrency test", "Detect stale writes", category.getId()),
            requesterContext
        );
        TransactionTemplate transactions = new TransactionTemplate(transactionManager);
        Incident current = transactions.execute(status -> {
            Incident loaded = incidentRepository.findById(opened.id()).orElseThrow();
            entityManager.detach(loaded);
            return loaded;
        });
        Incident stale = transactions.execute(status -> {
            Incident loaded = incidentRepository.findById(opened.id()).orElseThrow();
            entityManager.detach(loaded);
            return loaded;
        });
        assertThat(current).isNotNull();
        assertThat(stale).isNotNull();

        current.updateDetails("Current write", null, opened.updatedAt().plusSeconds(1));
        transactions.executeWithoutResult(status -> incidentRepository.saveAndFlush(current));
        stale.updateDetails("Stale write", null, opened.updatedAt().plusSeconds(2));

        assertThatThrownBy(() -> transactions.executeWithoutResult(
            status -> incidentRepository.saveAndFlush(stale)
        )).isInstanceOf(OptimisticLockingFailureException.class);
    }

    @Test
    void appliesRequestVisibilityAndCombinedFiltersBeforeDatabasePagination() {
        openIncident(
            new CreateIncidentRequest("Own incident one", "First incident", category.getId()),
            requesterContext
        );
        openIncident(
            new CreateIncidentRequest("Own incident two", "Second incident", category.getId()),
            requesterContext
        );
        String unique = UUID.randomUUID().toString();
        IncidentUser otherRequester = saveUser(new IncidentUser(
            UUID.randomUUID(),
            "local-other-requester-" + unique,
            "local-other-requester-" + unique + "@example.test",
            "Other Requester",
            "not-a-real-password",
            UserRole.USER,
            true
        ));
        openIncident(
            new CreateIncidentRequest("Other incident", "Not visible to requester", category.getId()),
            new ActorContext(otherRequester.getId(), UserRole.USER, null)
        );

        IncidentSearchRequest filters = new IncidentSearchRequest(
            IncidentStatus.OPEN,
            IncidentPriority.MEDIUM,
            team.getId(),
            null,
            null,
            null,
            0,
            1,
            IncidentSearchRequest.IncidentSortField.CREATED_AT,
            IncidentSearchRequest.SortDirection.ASC
        );
        PageResponse<IncidentResponse> page = incidentService.searchIncidents(filters, requesterContext);

        assertThat(page.totalElements()).isEqualTo(2);
        assertThat(page.totalPages()).isEqualTo(2);
        assertThat(page.content()).hasSize(1);
        assertThat(page.content().getFirst().requesterId()).isEqualTo(requester.getId());
    }

    @Test
    void resolvesAndReopensIncidentWithAuditableHistory() {
        String unique = UUID.randomUUID().toString();
        IncidentUser technician = new IncidentUser(
            UUID.randomUUID(),
            "local-tech-" + unique,
            "local-tech-" + unique + "@example.test",
            "Local Technician",
            "not-a-real-password",
            UserRole.TECHNICIAN,
            true
        );
        technician.addTeam(team);
        technician = saveUser(technician);
        ActorContext technicianContext = new ActorContext(
            technician.getId(),
            UserRole.TECHNICIAN,
            java.util.Set.of(team.getId())
        );
        IncidentResponse opened = openIncident(
            new CreateIncidentRequest("Resolve test", "Will resolve then reopen", category.getId()),
            requesterContext
        );
        incidentService.assignTechnician(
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
        incidentService.transitionIncident(
            opened.id(),
            new TransitionIncidentRequest(IncidentStatus.RESOLVED, "Driver reinstalled", null),
            technicianContext
        );
        IncidentResponse reopened = incidentService.transitionIncident(
            opened.id(),
            new TransitionIncidentRequest(IncidentStatus.IN_PROGRESS, null, "Issue returned"),
            technicianContext
        );

        assertThat(reopened.status()).isEqualTo(IncidentStatus.IN_PROGRESS);
        assertThat(reopened.solution()).isNull();
        assertThat(historyRepository.findByIncident_IdOrderByOccurredAtDesc(
            opened.id(),
            org.springframework.data.domain.PageRequest.of(0, 10)
        ).getContent())
            .extracting(IncidentHistoryEvent::getType)
            .contains(IncidentHistoryEventType.INCIDENT_RESOLVED, IncidentHistoryEventType.INCIDENT_REOPENED);
    }

    @Test
    void hidesOtherRequestersIncidentAndRequiresExplicitAssigneeChangeForTransfer() {
        IncidentResponse opened = openIncident(
            new CreateIncidentRequest("Visibility test", "Must remain hidden", category.getId()),
            requesterContext
        );
        String unique = UUID.randomUUID().toString();
        IncidentUser otherRequester = saveUser(new IncidentUser(
            UUID.randomUUID(),
            "local-hidden-requester-" + unique,
            "local-hidden-requester-" + unique + "@example.test",
            "Hidden Requester",
            "not-a-real-password",
            UserRole.USER,
            true
        ));
        assertThatThrownBy(() -> incidentService.getIncident(
            opened.id(),
            new ActorContext(otherRequester.getId(), UserRole.USER, null)
        )).isInstanceOf(IncidentNotFoundException.class);

        IncidentUser technician = new IncidentUser(
            UUID.randomUUID(),
            "local-transfer-tech-" + unique,
            "local-transfer-tech-" + unique + "@example.test",
            "Transfer Technician",
            "not-a-real-password",
            UserRole.TECHNICIAN,
            true
        );
        technician.addTeam(team);
        technician = saveUser(technician);
        IncidentUser manager = saveUser(new IncidentUser(
            UUID.randomUUID(),
            "local-transfer-manager-" + unique,
            "local-transfer-manager-" + unique + "@example.test",
            "Transfer Manager",
            "not-a-real-password",
            UserRole.MANAGER,
            true
        ));
        Team otherTeam = saveTeam(new Team(UUID.randomUUID(), "Local destination team " + unique, true));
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

    private IncidentResponse openIncident(CreateIncidentRequest request, ActorContext actor) {
        IncidentResponse response = incidentService.openIncident(request, actor);
        createdIncidentIds.add(response.id());
        return response;
    }

    private IncidentUser saveUser(IncidentUser user) {
        IncidentUser saved = userRepository.save(user);
        createdUserIds.add(saved.getId());
        return saved;
    }

    private Team saveTeam(Team team) {
        Team saved = teamRepository.save(team);
        createdTeamIds.add(saved.getId());
        return saved;
    }

    private IncidentCategory saveCategory(IncidentCategory category) {
        IncidentCategory saved = categoryRepository.save(category);
        createdCategoryIds.add(saved.getId());
        return saved;
    }
}
