ALTER TABLE incidents
    ADD COLUMN closed_at TIMESTAMPTZ;

UPDATE incidents incident
SET closed_at = COALESCE(
    (
        SELECT MAX(history.occurred_at)
        FROM incident_history history
        WHERE history.incident_id = incident.id
          AND history.event_type = 'INCIDENT_CLOSED'
    ),
    incident.updated_at
)
WHERE incident.status = 'CLOSED';
