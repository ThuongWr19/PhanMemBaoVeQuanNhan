-- ============================================================================
-- V8: Báo cáo và lưu trữ (S-12)
-- ============================================================================

-- 1) Bảng quarterly_reports (lưu báo cáo quý đã xuất)
CREATE TABLE IF NOT EXISTS quarterly_reports (
    id BIGSERIAL PRIMARY KEY,
    unit_id BIGINT REFERENCES units(id),
    year INT NOT NULL,
    quarter INT NOT NULL CHECK (quarter BETWEEN 1 AND 4),
    format VARCHAR(10) NOT NULL,  -- 'xlsx' | 'pdf'
    file_url VARCHAR(500) NOT NULL,
    stats_json JSONB NOT NULL,
    created_by BIGINT REFERENCES officers(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (unit_id, year, quarter, format)
);

-- 2) Bảng app_versions (S-13b: phát hành app)
CREATE TABLE IF NOT EXISTS app_versions (
    id BIGSERIAL PRIMARY KEY,
    version_code INT NOT NULL UNIQUE,
    version_name VARCHAR(20) NOT NULL,
    file_url VARCHAR(500) NOT NULL,
    release_note TEXT,
    mandatory BOOLEAN NOT NULL DEFAULT FALSE,
    created_by BIGINT REFERENCES officers(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- 3) Index cho job purge
CREATE INDEX IF NOT EXISTS idx_events_occurred_purge ON events(occurred_at);
CREATE INDEX IF NOT EXISTS idx_alerts_created_purge ON alerts(created_at);
CREATE INDEX IF NOT EXISTS idx_heartbeats_received ON heartbeats(received_at DESC);