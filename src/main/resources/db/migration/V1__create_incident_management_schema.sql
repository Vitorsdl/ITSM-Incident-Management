CREATE TABLE teams (
    id UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL UNIQUE,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE users (
    id UUID PRIMARY KEY,
    username VARCHAR(80) NOT NULL UNIQUE,
    email VARCHAR(254) NOT NULL UNIQUE,
    display_name VARCHAR(160) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL CHECK (role IN ('USER', 'TECHNICIAN', 'MANAGER', 'ADMIN')),
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE user_teams (
    user_id UUID NOT NULL REFERENCES users(id),
    team_id UUID NOT NULL REFERENCES teams(id),
    PRIMARY KEY (user_id, team_id)
);

CREATE TABLE incident_categories (
    id UUID PRIMARY KEY,
    name VARCHAR(120) NOT NULL UNIQUE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    team_id UUID NOT NULL REFERENCES teams(id)
);

CREATE TABLE incidents (
    id UUID PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(10000) NOT NULL,
    requester_id UUID NOT NULL REFERENCES users(id),
    category_id UUID NOT NULL REFERENCES incident_categories(id),
    priority VARCHAR(20) NOT NULL CHECK (priority IN ('CRITICAL', 'HIGH', 'MEDIUM', 'LOW')),
    status VARCHAR(30) NOT NULL CHECK (status IN (
        'OPEN', 'IN_TRIAGE', 'IN_PROGRESS', 'WAITING_FOR_USER', 'RESOLVED', 'CLOSED'
    )),
    responsible_team_id UUID NOT NULL REFERENCES teams(id),
    assigned_technician_id UUID REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    sla_started_at TIMESTAMPTZ NOT NULL,
    sla_due_at TIMESTAMPTZ NOT NULL,
    solution VARCHAR(2000),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_incidents_sla_window CHECK (sla_due_at >= sla_started_at)
);

CREATE TABLE incident_history (
    id UUID PRIMARY KEY,
    incident_id UUID NOT NULL REFERENCES incidents(id),
    event_type VARCHAR(40) NOT NULL CHECK (event_type IN (
        'INCIDENT_CREATED', 'INCIDENT_UPDATED', 'STATUS_CHANGED', 'PRIORITY_CHANGED', 'SLA_CHANGED',
        'CATEGORY_CHANGED', 'RESPONSIBLE_TEAM_CHANGED', 'TECHNICIAN_ASSIGNED',
        'TECHNICIAN_REPLACED', 'TECHNICIAN_UNASSIGNED', 'INCIDENT_RESOLVED',
        'INCIDENT_REOPENED', 'INCIDENT_CLOSED'
    )),
    author_id UUID NOT NULL REFERENCES users(id),
    occurred_at TIMESTAMPTZ NOT NULL,
    previous_values JSONB NOT NULL DEFAULT '{}'::jsonb,
    new_values JSONB NOT NULL DEFAULT '{}'::jsonb,
    justification VARCHAR(2000)
);

CREATE INDEX idx_incidents_requester_created ON incidents(requester_id, created_at DESC);
CREATE INDEX idx_incidents_team_created ON incidents(responsible_team_id, created_at DESC);
CREATE INDEX idx_incidents_assignee_created ON incidents(assigned_technician_id, created_at DESC);
CREATE INDEX idx_incidents_status_created ON incidents(status, created_at DESC);
CREATE INDEX idx_incident_history_incident_time ON incident_history(incident_id, occurred_at DESC);
