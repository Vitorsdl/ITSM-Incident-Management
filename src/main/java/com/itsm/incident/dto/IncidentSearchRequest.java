package com.itsm.incident.dto;

import com.itsm.incident.domain.IncidentPriority;
import com.itsm.incident.domain.IncidentStatus;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.time.Instant;
import java.util.UUID;

public record IncidentSearchRequest(
    IncidentStatus status,
    IncidentPriority priority,
    UUID responsibleTeamId,
    UUID assignedTechnicianId,
    Instant createdFrom,
    Instant createdTo,
    @Min(0) Integer page,
    @Min(1) @Max(100) Integer size,
    IncidentSortField sortBy,
    SortDirection sortDirection
) {

    public IncidentSearchRequest {
        if (page == null) {
            page = 0;
        }
        if (size == null) {
            size = 20;
        }
        if (sortBy == null) {
            sortBy = IncidentSortField.CREATED_AT;
        }
        if (sortDirection == null) {
            sortDirection = SortDirection.DESC;
        }
    }

    @AssertTrue(message = "createdFrom must be less than or equal to createdTo")
    public boolean isDateRangeValid() {
        return createdFrom == null || createdTo == null || !createdFrom.isAfter(createdTo);
    }

    public enum IncidentSortField {
        CREATED_AT,
        UPDATED_AT,
        PRIORITY,
        STATUS
    }

    public enum SortDirection {
        ASC,
        DESC
    }
}
