package com.itsm.incident.application;

import com.itsm.incident.domain.ActorContext;
import com.itsm.incident.domain.IncidentHistoryEventType;
import com.itsm.incident.domain.IncidentPriority;
import com.itsm.incident.domain.IncidentStatus;
import com.itsm.incident.domain.IncidentTransitionPolicy;
import com.itsm.incident.domain.IncidentVisibilityPolicy;
import com.itsm.incident.domain.PriorityChange;
import com.itsm.incident.domain.SlaPolicy;
import com.itsm.incident.domain.SlaSnapshot;
import com.itsm.incident.domain.UserRole;
import com.itsm.incident.dto.AssignTechnicianRequest;
import com.itsm.incident.dto.ChangePriorityRequest;
import com.itsm.incident.dto.ChangeResponsibleTeamRequest;
import com.itsm.incident.dto.CreateIncidentRequest;
import com.itsm.incident.dto.IncidentHistoryEventResponse;
import com.itsm.incident.dto.IncidentResponse;
import com.itsm.incident.dto.IncidentSearchRequest;
import com.itsm.incident.dto.PageResponse;
import com.itsm.incident.dto.TransitionIncidentRequest;
import com.itsm.incident.dto.UpdateIncidentRequest;
import com.itsm.incident.persistence.entity.Incident;
import com.itsm.incident.persistence.entity.IncidentCategory;
import com.itsm.incident.persistence.entity.IncidentHistoryEvent;
import com.itsm.incident.persistence.entity.IncidentUser;
import com.itsm.incident.persistence.entity.Team;
import com.itsm.incident.persistence.repository.IncidentCategoryRepository;
import com.itsm.incident.persistence.repository.IncidentHistoryRepository;
import com.itsm.incident.persistence.repository.IncidentRepository;
import com.itsm.incident.persistence.repository.IncidentSpecifications;
import com.itsm.incident.persistence.repository.IncidentUserRepository;
import com.itsm.incident.persistence.repository.TeamRepository;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class IncidentApplicationService implements IncidentUseCases {

    private static final int MAX_PAGE_SIZE = 100;

    private final IncidentRepository incidentRepository;
    private final IncidentCategoryRepository categoryRepository;
    private final IncidentUserRepository userRepository;
    private final TeamRepository teamRepository;
    private final IncidentHistoryRepository historyRepository;
    private final IncidentTransitionPolicy transitionPolicy;
    private final IncidentVisibilityPolicy visibilityPolicy;
    private final SlaPolicy slaPolicy;
    private final Clock clock;

    public IncidentApplicationService(
        IncidentRepository incidentRepository,
        IncidentCategoryRepository categoryRepository,
        IncidentUserRepository userRepository,
        TeamRepository teamRepository,
        IncidentHistoryRepository historyRepository,
        IncidentTransitionPolicy transitionPolicy,
        IncidentVisibilityPolicy visibilityPolicy,
        SlaPolicy slaPolicy,
        Clock clock
    ) {
        this.incidentRepository = incidentRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.teamRepository = teamRepository;
        this.historyRepository = historyRepository;
        this.transitionPolicy = transitionPolicy;
        this.visibilityPolicy = visibilityPolicy;
        this.slaPolicy = slaPolicy;
        this.clock = clock;
    }

    @Override
    public IncidentResponse openIncident(CreateIncidentRequest request, ActorContext actorContext) {
        if (request == null || isBlank(request.title()) || isBlank(request.description()) || request.categoryId() == null) {
            throw new IncidentValidationException("Title, description, and category are required");
        }
        validateLength(request.title(), 200, "title");
        validateLength(request.description(), 10_000, "description");

        IncidentUser actor = requireActiveActor(actorContext);
        IncidentCategory category = categoryRepository.findById(request.categoryId())
            .filter(IncidentCategory::isActive)
            .orElseThrow(() -> new IncidentValidationException("The selected category is inactive or does not exist"));
        Team team = category.getTeam();
        if (!team.isActive()) {
            throw new IncidentValidationException("The selected category has no active responsible team");
        }

        Instant now = clock.instant();
        SlaSnapshot sla = slaPolicy.start(IncidentPriority.MEDIUM, now);
        Incident incident = new Incident(
            UUID.randomUUID(),
            request.title().trim(),
            request.description().trim(),
            actor,
            category,
            IncidentPriority.MEDIUM,
            IncidentStatus.OPEN,
            team,
            now,
            now,
            sla.startedAt(),
            sla.dueAt()
        );
        incidentRepository.save(incident);
        appendHistory(
            incident,
            IncidentHistoryEventType.INCIDENT_CREATED,
            actor,
            now,
            Map.of(),
            Map.of(
                "status", IncidentStatus.OPEN.name(),
                "priority", IncidentPriority.MEDIUM.name(),
                "categoryId", category.getId().toString(),
                "responsibleTeamId", team.getId().toString(),
                "slaStartedAt", sla.startedAt().toString(),
                "slaDueAt", sla.dueAt().toString()
            ),
            null
        );
        return toResponse(incident);
    }

    @Override
    @Transactional(readOnly = true)
    public IncidentResponse getIncident(UUID incidentId, ActorContext actorContext) {
        IncidentUser actor = requireActiveActor(actorContext);
        Incident incident = requireIncident(incidentId);
        requireVisible(incident, actor);
        return toResponse(incident);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<IncidentResponse> searchIncidents(IncidentSearchRequest request, ActorContext actorContext) {
        if (request == null || !request.isDateRangeValid()) {
            throw new IncidentValidationException("Incident search filters are invalid");
        }
        validatePage(request.page(), request.size());

        IncidentUser actor = requireActiveActor(actorContext);
        Pageable pageable = PageRequest.of(
            request.page(),
            request.size(),
            Sort.by(
                request.sortDirection() == IncidentSearchRequest.SortDirection.ASC
                    ? Sort.Direction.ASC
                    : Sort.Direction.DESC,
                sortProperty(request.sortBy())
            )
        );
        List<UUID> teamIds = teamIds(actor).stream().toList();
        Page<Incident> page = incidentRepository.findAll(
            IncidentSpecifications.search(request, actor.getId(), actor.getRole(), teamIds),
            pageable
        );
        return new PageResponse<>(
            page.getContent().stream().map(this::toResponse).toList(),
            page.getNumber(),
            page.getSize(),
            page.getTotalElements(),
            page.getTotalPages()
        );
    }

    @Override
    public IncidentResponse updateIncident(
        UUID incidentId,
        UpdateIncidentRequest request,
        ActorContext actorContext
    ) {
        if (request == null || (request.title() == null && request.description() == null)) {
            throw new IncidentValidationException("At least one update field must be provided");
        }
        if (request.title() != null) {
            if (isBlank(request.title())) {
                throw new IncidentValidationException("Title cannot be blank");
            }
            validateLength(request.title(), 200, "title");
        }
        if (request.description() != null) {
            if (isBlank(request.description())) {
                throw new IncidentValidationException("Description cannot be blank");
            }
            validateLength(request.description(), 10_000, "description");
        }

        IncidentUser actor = requireActiveActor(actorContext);
        Incident incident = requireIncident(incidentId);
        requireCanUpdate(incident, actor);

        String previousTitle = incident.getTitle();
        String previousDescription = incident.getDescription();
        String title = request.title() == null ? previousTitle : request.title().trim();
        String description = request.description() == null ? previousDescription : request.description().trim();
        if (title.equals(previousTitle) && description.equals(previousDescription)) {
            return toResponse(incident);
        }

        Instant now = clock.instant();
        incident.updateDetails(title, description, now);
        incidentRepository.save(incident);
        appendHistory(
            incident,
            IncidentHistoryEventType.INCIDENT_UPDATED,
            actor,
            now,
            Map.of("title", previousTitle, "description", previousDescription),
            Map.of("title", title, "description", description),
            null
        );
        return toResponse(incident);
    }

    @Override
    public IncidentResponse transitionIncident(
        UUID incidentId,
        TransitionIncidentRequest request,
        ActorContext actorContext
    ) {
        if (request == null || request.targetStatus() == null) {
            throw new IncidentValidationException("Target status is required");
        }
        validateOptionalLength(request.solution(), 2_000, "solution");
        validateOptionalLength(request.justification(), 2_000, "justification");

        IncidentUser actor = requireActiveActor(actorContext);
        Incident incident = requireIncident(incidentId);
        requireCanTransition(incident, actor);
        transitionPolicy.validate(
            incident.getStatus(),
            request.targetStatus(),
            request.solution(),
            request.justification()
        );

        IncidentStatus previous = incident.getStatus();
        IncidentStatus target = request.targetStatus();
        String previousSolution = incident.getSolution();
        Instant now = clock.instant();
        incident.transitionTo(target, request.solution(), now);
        incidentRepository.save(incident);
        IncidentHistoryEventType type = switch (target) {
            case RESOLVED -> IncidentHistoryEventType.INCIDENT_RESOLVED;
            case CLOSED -> IncidentHistoryEventType.INCIDENT_CLOSED;
            case IN_PROGRESS -> previous == IncidentStatus.RESOLVED
                ? IncidentHistoryEventType.INCIDENT_REOPENED
                : IncidentHistoryEventType.STATUS_CHANGED;
            default -> IncidentHistoryEventType.STATUS_CHANGED;
        };
        appendHistory(
            incident,
            type,
            actor,
            now,
            previousTransitionValues(previous, target, previousSolution),
            transitionValues(target, request.solution(), previousSolution),
            request.justification()
        );
        return toResponse(incident);
    }

    @Override
    public IncidentResponse changePriority(
        UUID incidentId,
        ChangePriorityRequest request,
        ActorContext actorContext
    ) {
        if (request == null || request.priority() == null) {
            throw new IncidentValidationException("Priority is required");
        }
        IncidentUser actor = requireActiveActor(actorContext);
        requireManagerOrAdmin(actor);
        Incident incident = requireIncident(incidentId);
        requireVisible(incident, actor);
        if (incident.getStatus() == IncidentStatus.CLOSED) {
            throw new IncidentConflictException("Priority cannot be changed for a closed incident");
        }
        if (incident.getPriority() == request.priority()) {
            return toResponse(incident);
        }

        PriorityChange change = slaPolicy.changePriority(
            incident.getPriority(),
            incident.getSlaDueAt(),
            request.priority(),
            incident.getStatus()
        );
        Instant now = change.changedAt();
        incident.changePriority(change.newPriority(), now, change.newDueAt(), now);
        incidentRepository.save(incident);
        appendHistory(
            incident,
            IncidentHistoryEventType.PRIORITY_CHANGED,
            actor,
            now,
            Map.of(
                "priority", change.previousPriority().name(),
                "slaDueAt", change.previousDueAt().toString()
            ),
            Map.of(
                "priority", change.newPriority().name(),
                "slaDueAt", change.newDueAt().toString()
            ),
            null
        );
        appendHistory(
            incident,
            IncidentHistoryEventType.SLA_CHANGED,
            actor,
            now,
            Map.of("slaDueAt", change.previousDueAt().toString()),
            Map.of(
                "slaStartedAt", change.changedAt().toString(),
                "slaDueAt", change.newDueAt().toString()
            ),
            null
        );
        return toResponse(incident);
    }

    @Override
    public IncidentResponse changeResponsibleTeam(
        UUID incidentId,
        ChangeResponsibleTeamRequest request,
        ActorContext actorContext
    ) {
        if (request == null || request.teamId() == null) {
            throw new IncidentValidationException("Responsible team is required");
        }
        if (request.technicianId() != null && request.removeTechnicianAssignment()) {
            throw new IncidentValidationException("Choose a replacement technician or remove the assignment, not both");
        }
        IncidentUser actor = requireActiveActor(actorContext);
        if (!visibilityPolicy.canChangeResponsibleTeam(actor.getRole())) {
            throw new IncidentForbiddenException("Only managers and administrators may transfer incidents");
        }
        Incident incident = requireIncident(incidentId);
        requireVisible(incident, actor);
        Team newTeam = teamRepository.findById(request.teamId())
            .filter(Team::isActive)
            .orElseThrow(() -> new IncidentValidationException("The selected team is inactive or does not exist"));

        IncidentUser previousTechnician = incident.getAssignedTechnician();
        IncidentUser newTechnician = previousTechnician;
        if (request.technicianId() != null) {
            newTechnician = requireEligibleTechnician(request.technicianId(), newTeam);
        } else if (request.removeTechnicianAssignment()) {
            newTechnician = null;
        } else if (previousTechnician != null && !previousTechnician.belongsToTeam(newTeam.getId())) {
            throw new IncidentValidationException(
                "A technician outside the new team must be explicitly removed or replaced"
            );
        }

        Team previousTeam = incident.getResponsibleTeam();
        if (previousTeam.getId().equals(newTeam.getId()) && sameUser(previousTechnician, newTechnician)) {
            return toResponse(incident);
        }

        Instant now = clock.instant();
        incident.changeResponsibleTeam(newTeam, newTechnician, now);
        incidentRepository.save(incident);
        appendHistory(
            incident,
            IncidentHistoryEventType.RESPONSIBLE_TEAM_CHANGED,
            actor,
            now,
            Map.of("responsibleTeamId", previousTeam.getId().toString()),
            Map.of("responsibleTeamId", newTeam.getId().toString()),
            null
        );
        if (!sameUser(previousTechnician, newTechnician)) {
            appendTechnicianChange(incident, actor, now, previousTechnician, newTechnician);
        }
        return toResponse(incident);
    }

    @Override
    public IncidentResponse assignTechnician(
        UUID incidentId,
        AssignTechnicianRequest request,
        ActorContext actorContext
    ) {
        if (request == null || request.technicianId() == null) {
            throw new IncidentValidationException("Technician is required");
        }
        IncidentUser actor = requireActiveActor(actorContext);
        Incident incident = requireIncident(incidentId);
        requireVisible(incident, actor);
        if (!visibilityPolicy.canAssignTechnician(
            actor.getRole(),
            incident.getResponsibleTeam().getId(),
            teamIds(actor)
        )) {
            throw new IncidentForbiddenException("You may not assign technicians for this incident");
        }
        if (actor.getRole() == UserRole.TECHNICIAN
            && !actor.getId().equals(request.technicianId())) {
            throw new IncidentForbiddenException("Technicians may only assume incidents themselves");
        }
        IncidentUser technician = requireEligibleTechnician(
            request.technicianId(),
            incident.getResponsibleTeam()
        );
        IncidentUser previous = incident.getAssignedTechnician();
        if (sameUser(previous, technician)) {
            return toResponse(incident);
        }
        if (actor.getRole() == UserRole.TECHNICIAN && previous != null) {
            throw new IncidentValidationException("Incident is already assigned to another technician");
        }

        Instant now = clock.instant();
        incident.assignTechnician(technician, now);
        incidentRepository.save(incident);
        appendTechnicianChange(incident, actor, now, previous, technician);
        return toResponse(incident);
    }

    @Override
    public void removeTechnicianAssignment(UUID incidentId, ActorContext actorContext) {
        IncidentUser actor = requireActiveActor(actorContext);
        Incident incident = requireIncident(incidentId);
        requireVisible(incident, actor);
        IncidentUser previous = incident.getAssignedTechnician();
        if (previous == null) {
            return;
        }
        boolean manager = actor.getRole() == UserRole.MANAGER || actor.getRole() == UserRole.ADMIN;
        boolean assignedTechnician = actor.getRole() == UserRole.TECHNICIAN
            && actor.getId().equals(previous.getId())
            && previous.belongsToTeam(incident.getResponsibleTeam().getId());
        if (!manager && !assignedTechnician) {
            throw new IncidentForbiddenException("You may not remove this technician assignment");
        }

        Instant now = clock.instant();
        incident.assignTechnician(null, now);
        incidentRepository.save(incident);
        appendTechnicianChange(incident, actor, now, previous, null);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<IncidentHistoryEventResponse> getIncidentHistory(
        UUID incidentId,
        int page,
        int size,
        ActorContext actorContext
    ) {
        validatePage(page, size);
        IncidentUser actor = requireActiveActor(actorContext);
        Incident incident = requireIncident(incidentId);
        requireVisible(incident, actor);
        Page<IncidentHistoryEvent> events = historyRepository.findByIncident_IdOrderByOccurredAtDesc(
            incidentId,
            PageRequest.of(page, size)
        );
        return new PageResponse<>(
            events.getContent().stream().map(this::toHistoryResponse).toList(),
            events.getNumber(),
            events.getSize(),
            events.getTotalElements(),
            events.getTotalPages()
        );
    }

    private IncidentUser requireActiveActor(ActorContext actorContext) {
        if (actorContext == null) {
            throw new IncidentForbiddenException("An authenticated actor is required");
        }
        IncidentUser actor = userRepository.findById(actorContext.userId())
            .filter(IncidentUser::isActive)
            .orElseThrow(() -> new IncidentForbiddenException("The authenticated user is inactive or unavailable"));
        if (actor.getRole() != actorContext.role()) {
            throw new IncidentForbiddenException("The supplied actor role does not match the authenticated user");
        }
        return actor;
    }

    private Incident requireIncident(UUID incidentId) {
        if (incidentId == null) {
            throw new IncidentValidationException("Incident ID is required");
        }
        return incidentRepository.findById(incidentId)
            .orElseThrow(() -> new IncidentNotFoundException("Incident not found"));
    }

    private void requireVisible(Incident incident, IncidentUser actor) {
        if (!visibilityPolicy.canView(
            actor.getRole(),
            actor.getId(),
            incident.getRequester().getId(),
            incident.getResponsibleTeam().getId(),
            teamIds(actor)
        )) {
            throw new IncidentNotFoundException("Incident not found");
        }
    }

    private void requireCanUpdate(Incident incident, IncidentUser actor) {
        if (!visibilityPolicy.canUpdateIncident(
            actor.getRole(),
            actor.getId(),
            incident.getRequester().getId(),
            incident.getResponsibleTeam().getId(),
            teamIds(actor)
        )) {
            throw new IncidentNotFoundException("Incident not found");
        }
    }

    private void requireCanTransition(Incident incident, IncidentUser actor) {
        if (!visibilityPolicy.canTransitionIncident(
            actor.getRole(),
            incident.getResponsibleTeam().getId(),
            teamIds(actor)
        )) {
            throw new IncidentForbiddenException("You may not transition this incident");
        }
    }

    private void requireManagerOrAdmin(IncidentUser actor) {
        if (actor.getRole() != UserRole.MANAGER && actor.getRole() != UserRole.ADMIN) {
            throw new IncidentForbiddenException("This operation requires a manager or administrator");
        }
    }

    private IncidentUser requireEligibleTechnician(UUID technicianId, Team team) {
        IncidentUser technician = userRepository.findById(technicianId)
            .filter(IncidentUser::isActive)
            .orElseThrow(() -> new IncidentValidationException("The technician is inactive or does not exist"));
        if (!visibilityPolicy.isTechnicianEligibleForTeam(
            technician.getRole(),
            teamIds(technician),
            team.getId()
        )) {
            throw new IncidentValidationException("The technician must belong to the responsible team");
        }
        return technician;
    }

    private void appendTechnicianChange(
        Incident incident,
        IncidentUser actor,
        Instant occurredAt,
        IncidentUser previous,
        IncidentUser current
    ) {
        IncidentHistoryEventType type;
        if (previous == null) {
            type = IncidentHistoryEventType.TECHNICIAN_ASSIGNED;
        } else if (current == null) {
            type = IncidentHistoryEventType.TECHNICIAN_UNASSIGNED;
        } else {
            type = IncidentHistoryEventType.TECHNICIAN_REPLACED;
        }
        Map<String, String> oldValues = previous == null
            ? Map.of()
            : Map.of("assignedTechnicianId", previous.getId().toString());
        Map<String, String> newValues = current == null
            ? Map.of()
            : Map.of("assignedTechnicianId", current.getId().toString());
        appendHistory(incident, type, actor, occurredAt, oldValues, newValues, null);
    }

    private Map<String, String> transitionValues(
        IncidentStatus target,
        String solution,
        String previousSolution
    ) {
        if (target == IncidentStatus.RESOLVED) {
            return Map.of("status", target.name(), "solution", solution);
        }
        if (target == IncidentStatus.IN_PROGRESS && previousSolution != null) {
            return Map.of("status", target.name(), "solution", "");
        }
        return Map.of("status", target.name());
    }

    private Map<String, String> previousTransitionValues(
        IncidentStatus previous,
        IncidentStatus target,
        String previousSolution
    ) {
        if (previous == IncidentStatus.RESOLVED && target == IncidentStatus.IN_PROGRESS) {
            return Map.of("status", previous.name(), "solution", previousSolution);
        }
        return Map.of("status", previous.name());
    }

    private void appendHistory(
        Incident incident,
        IncidentHistoryEventType type,
        IncidentUser actor,
        Instant occurredAt,
        Map<String, String> previousValues,
        Map<String, String> newValues,
        String justification
    ) {
        historyRepository.save(new IncidentHistoryEvent(
            UUID.randomUUID(),
            incident,
            type,
            actor,
            occurredAt,
            previousValues,
            newValues,
            justification
        ));
    }

    private IncidentResponse toResponse(Incident incident) {
        return new IncidentResponse(
            incident.getId(),
            incident.getTitle(),
            incident.getDescription(),
            incident.getRequester().getId(),
            incident.getCategory().getId(),
            incident.getPriority(),
            incident.getStatus(),
            incident.getResponsibleTeam().getId(),
            incident.getAssignedTechnician() == null ? null : incident.getAssignedTechnician().getId(),
            incident.getCreatedAt(),
            incident.getUpdatedAt(),
            incident.getSlaDueAt(),
            incident.getStatus() != IncidentStatus.CLOSED
                && slaPolicy.isNearDue(incident.getPriority(), incident.getSlaDueAt()),
            incident.getClosedAt() == null
                ? slaPolicy.isBreached(incident.getSlaDueAt())
                : slaPolicy.isBreached(incident.getSlaDueAt(), incident.getClosedAt()),
            incident.getSolution()
        );
    }

    private IncidentHistoryEventResponse toHistoryResponse(IncidentHistoryEvent event) {
        return new IncidentHistoryEventResponse(
            event.getId(),
            event.getIncident().getId(),
            event.getType(),
            event.getAuthor().getId(),
            event.getOccurredAt(),
            event.getPreviousValues(),
            event.getNewValues(),
            event.getJustification()
        );
    }

    private Set<UUID> teamIds(IncidentUser actor) {
        Set<Team> teams = actor.getTeams();
        return teams.stream().map(Team::getId).collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    private boolean sameUser(IncidentUser left, IncidentUser right) {
        return left == null ? right == null : right != null && left.getId().equals(right.getId());
    }

    private String sortProperty(IncidentSearchRequest.IncidentSortField sortBy) {
        if (sortBy == null) {
            return "createdAt";
        }
        return switch (sortBy) {
            case CREATED_AT -> "createdAt";
            case UPDATED_AT -> "updatedAt";
            case PRIORITY -> "priority";
            case STATUS -> "status";
        };
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new IncidentValidationException("Page must be non-negative and page size must be between 1 and 100");
        }
    }

    private void validateLength(String value, int max, String field) {
        if (value.length() > max) {
            throw new IncidentValidationException("%s must not exceed %d characters".formatted(field, max));
        }
    }

    private void validateOptionalLength(String value, int max, String field) {
        if (value != null) {
            validateLength(value, max, field);
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
