CREATE INDEX IF NOT EXISTS idx_events_soldier_occurred
    ON events(soldier_id, occurred_at DESC);

CREATE INDEX IF NOT EXISTS idx_events_severity_occurred
    ON events(severity, occurred_at DESC);

CREATE INDEX IF NOT EXISTS idx_events_event_type
    ON events(event_type);

CREATE INDEX IF NOT EXISTS idx_events_domain
    ON events(domain);

CREATE INDEX IF NOT EXISTS idx_alerts_event_id
    ON alerts(event_id);

CREATE INDEX IF NOT EXISTS idx_heartbeats_device_received
    ON heartbeats(device_id, received_at DESC);