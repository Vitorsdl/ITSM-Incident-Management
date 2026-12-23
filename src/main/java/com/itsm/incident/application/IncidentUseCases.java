package com.itsm.incident.application;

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

import java.util.UUID;

public interface IncidentUseCases {

    IncidentResponse openIncident(CreateIncidentRequest request, ActorContext actor);

    IncidentResponse getIncident(UUID incidentId, ActorContext actor);

    PageResponse<IncidentResponse> searchIncidents(IncidentSearchRequest request, ActorContext actor);

    IncidentResponse updateIncident(UUID incidentId, UpdateIncidentRequest request, ActorContext actor);

    IncidentResponse transitionIncident(
        UUID incidentId,
        TransitionIncidentRequest request,
        ActorContext actor
    );

    IncidentResponse changePriority(
        UUID incidentId,
        ChangePriorityRequest request,
        ActorContext actor
    );

    IncidentResponse changeResponsibleTeam(
        UUID incidentId,
        ChangeResponsibleTeamRequest request,
        ActorContext actor
    );

    IncidentResponse assignTechnician(
        UUID incidentId,
        AssignTechnicianRequest request,
        ActorContext actor
    );

    void removeTechnicianAssignment(UUID incidentId, ActorContext actor);

    PageResponse<IncidentHistoryEventResponse> getIncidentHistory(
        UUID incidentId,
        int page,
        int size,
        ActorContext actor
    );
}
