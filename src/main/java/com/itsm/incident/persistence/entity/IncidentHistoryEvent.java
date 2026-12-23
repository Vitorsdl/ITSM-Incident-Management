package com.itsm.incident.persistence.entity;

import com.itsm.incident.domain.IncidentHistoryEventType;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "incident_history")
public class IncidentHistoryEvent {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "incident_id", nullable = false, updatable = false)
    private Incident incident;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 40, updatable = false)
    private IncidentHistoryEventType type;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false, updatable = false)
    private IncidentUser author;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "previous_values", nullable = false, columnDefinition = "jsonb", updatable = false)
    private Map<String, String> previousValues;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "new_values", nullable = false, columnDefinition = "jsonb", updatable = false)
    private Map<String, String> newValues;

    @Column(length = 2000, updatable = false)
    private String justification;

    protected IncidentHistoryEvent() {
    }

    public IncidentHistoryEvent(
        UUID id,
        Incident incident,
        IncidentHistoryEventType type,
        IncidentUser author,
        Instant occurredAt,
        Map<String, String> previousValues,
        Map<String, String> newValues,
        String justification
    ) {
        this.id = id;
        this.incident = incident;
        this.type = type;
        this.author = author;
        this.occurredAt = occurredAt;
        this.previousValues = previousValues == null ? Map.of() : Map.copyOf(previousValues);
        this.newValues = newValues == null ? Map.of() : Map.copyOf(newValues);
        this.justification = justification;
    }

    public UUID getId() {
        return id;
    }

    public Incident getIncident() {
        return incident;
    }

    public IncidentHistoryEventType getType() {
        return type;
    }

    public IncidentUser getAuthor() {
        return author;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public Map<String, String> getPreviousValues() {
        return previousValues;
    }

    public Map<String, String> getNewValues() {
        return newValues;
    }

    public String getJustification() {
        return justification;
    }
}
