-- 1) Bo sung cot con thieu cho roster_imports (V1 chua co)
ALTER TABLE roster_imports ADD COLUMN IF NOT EXISTS error_count INT NOT NULL DEFAULT 0;
ALTER TABLE roster_imports ADD COLUMN IF NOT EXISTS unit_id BIGINT REFERENCES units(id);

-- 2) Quan so theo file Excel (tach biet voi soldiers = nguoi da dang ky)
CREATE TABLE IF NOT EXISTS roster_entries (
    id             BIGSERIAL PRIMARY KEY,
    import_id      BIGINT REFERENCES roster_imports(id) ON DELETE SET NULL,
    service_number VARCHAR(50) UNIQUE NOT NULL,
    full_name      VARCHAR(255) NOT NULL,
    birth_date     DATE,
    rank           VARCHAR(50),
    position       VARCHAR(100),
    unit_id        BIGINT REFERENCES units(id),
    unit_code      VARCHAR(50),
    phone          VARCHAR(20),
    active         BOOLEAN NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_roster_entries_unit   ON roster_entries(unit_id);
CREATE INDEX IF NOT EXISTS idx_roster_entries_active ON roster_entries(active);

-- 3) Bang tam chua tung dong Excel de xem truoc / bao loi
CREATE TABLE IF NOT EXISTS roster_import_rows (
    id             BIGSERIAL PRIMARY KEY,
    import_id      BIGINT NOT NULL REFERENCES roster_imports(id) ON DELETE CASCADE,
    row_no         INT NOT NULL,
    service_number VARCHAR(50),
    full_name      VARCHAR(255),
    birth_date_raw VARCHAR(40),
    birth_date     DATE,
    rank           VARCHAR(50),
    position       VARCHAR(100),
    unit_code      VARCHAR(50),
    unit_id        BIGINT REFERENCES units(id),
    phone          VARCHAR(30),
    error          TEXT
);

CREATE INDEX IF NOT EXISTS idx_roster_rows_import ON roster_import_rows(import_id, row_no);

-- 4) Ho tro go app: tim nhanh theo device + status
CREATE INDEX IF NOT EXISTS idx_removal_device_status ON removal_requests(device_id, status);