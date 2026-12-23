package com.itsm.incident.persistence.entity;

import com.itsm.incident.domain.IncidentPriority;
import com.itsm.incident.domain.IncidentStatus;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "incidents")
public class Incident {

    @Id
    private UUID id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 10000)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requester_id", nullable = false)
    private IncidentUser requester;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private IncidentCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private IncidentPriority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private IncidentStatus status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "responsible_team_id", nullable = false)
    private Team responsibleTeam;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_technician_id")
    private IncidentUser assignedTechnician;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "sla_started_at", nullable = false)
    private Instant slaStartedAt;

    @Column(name = "sla_due_at", nullable = false)
    private Instant slaDueAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(length = 2000)
    private String solution;

    @Version
    @Column(nullable = false)
    private long version;

    protected Incident() {
    }

    public Incident(
        UUID id,
        String title,
        String description,
        IncidentUser requester,
        IncidentCategory category,
        IncidentPriority priority,
        IncidentStatus status,
        Team responsibleTeam,
        Instant createdAt,
        Instant updatedAt,
        Instant slaStartedAt,
        Instant slaDueAt
    ) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.requester = requester;
        this.category = category;
        this.priority = priority;
        this.status = status;
        this.responsibleTeam = responsibleTeam;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.slaStartedAt = slaStartedAt;
        this.slaDueAt = slaDueAt;
    }

    public void updateDetails(String title, String description, Instant updatedAt) {
        if (title != null) {
            this.title = title;
        }
        if (description != null) {
            this.description = description;
        }
        this.updatedAt = updatedAt;
    }

    public void transitionTo(IncidentStatus status, String solution, Instant updatedAt) {
        IncidentStatus previousStatus = this.status;
        this.status = status;
        if (status == IncidentStatus.RESOLVED) {
            this.solution = solution;
        } else if (status == IncidentStatus.IN_PROGRESS && previousStatus == IncidentStatus.RESOLVED) {
            this.solution = null;
        }
        this.closedAt = status == IncidentStatus.CLOSED ? updatedAt : null;
        this.updatedAt = updatedAt;
    }

    public void changePriority(IncidentPriority priority, Instant slaStartedAt, Instant slaDueAt, Instant updatedAt) {
        this.priority = priority;
        this.slaStartedAt = slaStartedAt;
        this.slaDueAt = slaDueAt;
        this.updatedAt = updatedAt;
    }

    public void changeResponsibleTeam(Team responsibleTeam, IncidentUser assignedTechnician, Instant updatedAt) {
        this.responsibleTeam = responsibleTeam;
        this.assignedTechnician = assignedTechnician;
        this.updatedAt = updatedAt;
    }

    public void assignTechnician(IncidentUser technician, Instant updatedAt) {
        this.assignedTechnician = technician;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public IncidentUser getRequester() {
        return requester;
    }

    public IncidentCategory getCategory() {
        return category;
    }

    public IncidentPriority getPriority() {
        return priority;
    }

    public IncidentStatus getStatus() {
        return status;
    }

    public Team getResponsibleTeam() {
        return responsibleTeam;
    }

    public IncidentUser getAssignedTechnician() {
        return assignedTechnician;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public Instant getSlaStartedAt() {
        return slaStartedAt;
    }

    public Instant getSlaDueAt() {
        return slaDueAt;
    }

    public Instant getClosedAt() {
        return closedAt;
    }

    public String getSolution() {
        return solution;
    }

    public long getVersion() {
        return version;
    }
}
