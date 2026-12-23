package com.itsm.incident.persistence.repository;

import com.itsm.incident.persistence.entity.IncidentHistoryEvent;

import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IncidentHistoryRepository extends JpaRepository<IncidentHistoryEvent, UUID> {

    Page<IncidentHistoryEvent> findByIncident_IdOrderByOccurredAtDesc(UUID incidentId, Pageable pageable);
}
