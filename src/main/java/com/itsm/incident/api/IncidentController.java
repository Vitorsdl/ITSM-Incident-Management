package com.itsm.incident.api;

import com.itsm.incident.application.IncidentUseCases;
import com.itsm.incident.domain.ActorContext;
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
import com.itsm.security.CurrentActorProvider;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.net.URI;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/v1/incidents")
@SecurityRequirement(name = "bearerAuth")
@Tag(name = "Incidents", description = "Incident lifecycle, assignment, search, and history")
public class IncidentController {

    private final IncidentUseCases incidentUseCases;
    private final CurrentActorProvider currentActorProvider;

    public IncidentController(
        IncidentUseCases incidentUseCases,
        CurrentActorProvider currentActorProvider
    ) {
        this.incidentUseCases = incidentUseCases;
        this.currentActorProvider = currentActorProvider;
    }

    @PostMapping
    @Operation(summary = "Open an incident", description = "Creates an incident for the authenticated user.")
    public ResponseEntity<IncidentResponse> openIncident(@Valid @RequestBody CreateIncidentRequest request) {
        IncidentResponse response = incidentUseCases.openIncident(request, currentActor());
        return ResponseEntity.created(URI.create("/api/v1/incidents/" + response.id())).body(response);
    }

    @GetMapping
    @Operation(summary = "Search incidents", description = "Returns a paginated list limited by the authenticated user's visibility.")
    public PageResponse<IncidentResponse> searchIncidents(@Valid @ModelAttribute IncidentSearchRequest request) {
        return incidentUseCases.searchIncidents(request, currentActor());
    }

    @GetMapping("/{incidentId}")
    @Operation(summary = "Get an incident")
    public IncidentResponse getIncident(@PathVariable UUID incidentId) {
        return incidentUseCases.getIncident(incidentId, currentActor());
    }

    @PatchMapping("/{incidentId}")
    @Operation(summary = "Update incident text", description = "Updates the incident title and/or description.")
    public IncidentResponse updateIncident(
        @PathVariable UUID incidentId,
        @Valid @RequestBody UpdateIncidentRequest request
    ) {
        return incidentUseCases.updateIncident(incidentId, request, currentActor());
    }

    @PostMapping("/{incidentId}/transitions")
    @Operation(summary = "Transition incident status")
    public IncidentResponse transitionIncident(
        @PathVariable UUID incidentId,
        @Valid @RequestBody TransitionIncidentRequest request
    ) {
        return incidentUseCases.transitionIncident(incidentId, request, currentActor());
    }

    @PatchMapping("/{incidentId}/priority")
    @Operation(summary = "Change incident priority")
    public IncidentResponse changePriority(
        @PathVariable UUID incidentId,
        @Valid @RequestBody ChangePriorityRequest request
    ) {
        return incidentUseCases.changePriority(incidentId, request, currentActor());
    }

    @PatchMapping("/{incidentId}/team")
    @Operation(summary = "Change the responsible team")
    public IncidentResponse changeResponsibleTeam(
        @PathVariable UUID incidentId,
        @Valid @RequestBody ChangeResponsibleTeamRequest request
    ) {
        return incidentUseCases.changeResponsibleTeam(incidentId, request, currentActor());
    }

    @PutMapping("/{incidentId}/technician")
    @Operation(summary = "Assign a technician")
    public IncidentResponse assignTechnician(
        @PathVariable UUID incidentId,
        @Valid @RequestBody AssignTechnicianRequest request
    ) {
        return incidentUseCases.assignTechnician(incidentId, request, currentActor());
    }

    @DeleteMapping("/{incidentId}/technician")
    @Operation(summary = "Remove the assigned technician")
    public ResponseEntity<Void> removeTechnicianAssignment(@PathVariable UUID incidentId) {
        incidentUseCases.removeTechnicianAssignment(incidentId, currentActor());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{incidentId}/history")
    @Operation(summary = "Get incident history", description = "Returns the append-only audit history for an incident.")
    public PageResponse<IncidentHistoryEventResponse> getIncidentHistory(
        @PathVariable UUID incidentId,
        @RequestParam(defaultValue = "0") @Min(0) int page,
        @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        ActorContext actor = currentActor();
        return incidentUseCases.getIncidentHistory(incidentId, page, size, actor);
    }

    private ActorContext currentActor() {
        return currentActorProvider.currentActor();
    }
}
