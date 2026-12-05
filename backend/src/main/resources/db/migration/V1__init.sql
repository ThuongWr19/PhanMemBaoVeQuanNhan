-- ============================================================================
-- V1: Toan bo schema theo dac ta phan mem bao ve dien thoai quan nhan v2.0
-- ============================================================================

-- ---------------------------------------------------------------------------
-- ENUM TYPES
-- ---------------------------------------------------------------------------
CREATE TYPE platform_type AS ENUM ('ANDROID', 'IOS');
CREATE TYPE unit_level AS ENUM ('REGION', 'REGIMENT', 'BATTALION', 'COMPANY', 'PLATOON');
CREATE TYPE user_role AS ENUM ('QN', 'CB1', 'CB2', 'QT');
CREATE TYPE officer_status AS ENUM ('ACTIVE', 'LOCKED', 'DISABLED');
CREATE TYPE session_state AS ENUM ('PENDING_OTP', 'ACTIVE', 'REVOKED', 'EXPIRED');
CREATE TYPE registration_status AS ENUM ('PENDING', 'ROSTER_MISMATCH', 'APPROVED', 'REJECTED');
CREATE TYPE roster_change_type AS ENUM ('NEW', 'REMOVED', 'UNIT_CHANGED');
CREATE TYPE block_category AS ENUM ('GAMBLING', 'BETTING', 'SCAM', 'DRUG');
CREATE TYPE block_status AS ENUM ('PENDING', 'ACTIVE', 'INACTIVE', 'REJECTED');
CREATE TYPE weekend_kind AS ENUM ('REGULAR', 'EXTRA', 'SUSPENSION');
CREATE TYPE event_type AS ENUM (
  'BLOCKED_VISIT',          -- vao nham 1 lan (ghi nhan)
  'DELIBERATE_ACCESS',      -- co tinh truy cap trong 2 phut (do)
  'NAIVE_REPEAT_3',         -- vao nham >= 3 lan trong khung (vang)
  'VPN_OFF',                -- tat VPN / VPN khac chiem (do)
  'ADMIN_OFF',              -- tat quyen quan tri (do)
  'APP_REMOVED_UNAUTH',     -- go app chua phep (do)
  'DEVICE_OFF',             -- tat nguon / het pin (ghi nhan)
  'HEARTBEAT_LOST_15',      -- mat lien lac > 15 phut (vang, server sinh)
  'PROTECT_LATE_60'         -- dau khung > 60 phut chua bat (vang, server sinh)
);
CREATE TYPE severity_level AS ENUM ('RED', 'YELLOW', 'RECORD');
CREATE TYPE event_source AS ENUM ('APP', 'SERVER');
CREATE TYPE alert_status AS ENUM ('NEW', 'ACKED', 'ESCALATED', 'CONFISCATED', 'RESOLVED', 'DISMISSED');
CREATE TYPE notification_type AS ENUM ('NEW_ALERT', 'REMINDER_5MIN', 'ESCALATED_TO_CB2', 'SUMMARY_WEEKEND');
CREATE TYPE removal_reason AS ENUM ('DISCHARGE', 'TRANSFER_REGION', 'END_TOUR', 'CHANGE_DEVICE');
CREATE TYPE removal_status AS ENUM ('PENDING', 'APPROVED', 'REJECTED', 'COMPLETED', 'CANCELED');

-- ---------------------------------------------------------------------------
-- 1) UNITS - cay don vi nhieu cap (S-01)
-- ---------------------------------------------------------------------------
CREATE TABLE units (
  id            BIGSERIAL PRIMARY KEY,
  code          VARCHAR(50) UNIQUE NOT NULL,
  name          VARCHAR(255) NOT NULL,
  level         unit_level NOT NULL,
  parent_id     BIGINT REFERENCES units(id) ON DELETE SET NULL,
  path          VARCHAR(500),                   -- vd "1.2.5" de query de dang
  active        BOOLEAN NOT NULL DEFAULT TRUE,
  created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_units_parent ON units(parent_id);
CREATE INDEX idx_units_level ON units(level);
CREATE INDEX idx_units_active ON units(active);

-- ---------------------------------------------------------------------------
-- 2) SOLDIERS - quan nhan (A-02)
-- ---------------------------------------------------------------------------
CREATE TABLE soldiers (
  id             BIGSERIAL PRIMARY KEY,
  full_name      VARCHAR(255) NOT NULL,
  service_number VARCHAR(50) UNIQUE NOT NULL,
  birth_date     DATE,
  rank           VARCHAR(50),
  position       VARCHAR(100),
  unit_id        BIGINT NOT NULL REFERENCES units(id),
  phone          VARCHAR(20),
  active         BOOLEAN NOT NULL DEFAULT TRUE,
  created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_soldiers_unit ON soldiers(unit_id);
CREATE INDEX idx_soldiers_active ON soldiers(active);

-- ---------------------------------------------------------------------------
-- 3) DEVICES - may (A-03, A-17)
-- ---------------------------------------------------------------------------
CREATE TABLE devices (
  id                     BIGSERIAL PRIMARY KEY,
  soldier_id             BIGINT NOT NULL REFERENCES soldiers(id) ON DELETE CASCADE,
  platform               platform_type NOT NULL DEFAULT 'ANDROID',
  brand                  VARCHAR(100),
  model                  VARCHAR(100),
  android_version        VARCHAR(20),
  android_id             VARCHAR(100),
  imei                   VARCHAR(20),           -- nhap tay, tu Android 10 app thuong khong doc duoc
  machine_code           VARCHAR(100) UNIQUE NOT NULL,   -- UUID do server sinh
  qr_signature           VARCHAR(255),          -- HMAC(machine_code, server_secret)
  qr_signature_issued_at TIMESTAMPTZ,
  app_version            VARCHAR(20),
  last_seen_at           TIMESTAMPTZ,
  active                 BOOLEAN NOT NULL DEFAULT TRUE,
  created_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at             TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_devices_machine_code ON devices(machine_code);
CREATE INDEX idx_devices_soldier ON devices(soldier_id);
CREATE INDEX idx_devices_android_id ON devices(android_id);
CREATE INDEX idx_devices_active ON devices(active);

-- ---------------------------------------------------------------------------
-- 4) OFFICERS - can bo (CB1, CB2, QT) - dang nhap 2 lop (§2)
-- ---------------------------------------------------------------------------
CREATE TABLE officers (
  id                    BIGSERIAL PRIMARY KEY,
  username              VARCHAR(100) UNIQUE NOT NULL,
  password_hash         VARCHAR(255) NOT NULL,  -- BCrypt
  full_name             VARCHAR(255) NOT NULL,
  rank                  VARCHAR(50),
  position              VARCHAR(100),
  phone                 VARCHAR(20),
  email                 VARCHAR(150),
  role                  user_role NOT NULL CHECK (role IN ('CB1','CB2','QT')),
  unit_id               BIGINT REFERENCES units(id),  -- NULL cho QT toan he thong
  status                officer_status NOT NULL DEFAULT 'ACTIVE',
  otp_enabled           BOOLEAN NOT NULL DEFAULT TRUE,
  otp_secret            VARCHAR(64),            -- TOTP Base32
  must_change_password  BOOLEAN NOT NULL DEFAULT TRUE,
  last_login_at         TIMESTAMPTZ,
  failed_login_count    INT NOT NULL DEFAULT 0,
  locked_until          TIMESTAMPTZ,
  created_by            BIGINT REFERENCES officers(id),
  created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_officers_unit ON officers(unit_id);
CREATE INDEX idx_officers_role ON officers(role);
CREATE INDEX idx_officers_status ON officers(status);

-- 4b) Phien dang nhap - refresh token, state PENDING_OTP -> ACTIVE
CREATE TABLE officer_sessions (
  id                  BIGSERIAL PRIMARY KEY,
  officer_id          BIGINT NOT NULL REFERENCES officers(id) ON DELETE CASCADE,
  refresh_token_hash  VARCHAR(255) NOT NULL,
  state               session_state NOT NULL DEFAULT 'PENDING_OTP',
  user_agent          VARCHAR(500),
  ip_address          VARCHAR(45),
  expires_at          TIMESTAMPTZ NOT NULL,
  otp_verified_at     TIMESTAMPTZ,
  revoked_at          TIMESTAMPTZ,
  created_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_sessions_officer ON officer_sessions(officer_id);
CREATE INDEX idx_sessions_state ON officer_sessions(state);
CREATE INDEX idx_sessions_expires ON officer_sessions(expires_at);

-- 4c) Chong replay OTP (TOTP 30s co the bi dung lai trong cung cua so)
CREATE TABLE otp_used (
  id         BIGSERIAL PRIMARY KEY,
  officer_id BIGINT NOT NULL REFERENCES officers(id) ON DELETE CASCADE,
  otp_code   VARCHAR(10) NOT NULL,
  used_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE(officer_id, otp_code, used_at)
);
CREATE INDEX idx_otp_used_officer_time ON otp_used(officer_id, used_at DESC);

-- ---------------------------------------------------------------------------
-- 5) REGULATIONS - quy che (A-04)
-- ---------------------------------------------------------------------------
CREATE TABLE regulations (
  id             BIGSERIAL PRIMARY KEY,
  version        VARCHAR(20) UNIQUE NOT NULL,
  title          VARCHAR(255) NOT NULL,
  content        TEXT NOT NULL,
  effective_from TIMESTAMPTZ NOT NULL,
  active         BOOLEAN NOT NULL DEFAULT TRUE,
  created_by     BIGINT REFERENCES officers(id),
  created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE regulation_acceptances (
  id              BIGSERIAL PRIMARY KEY,
  soldier_id      BIGINT NOT NULL REFERENCES soldiers(id) ON DELETE CASCADE,
  regulation_id   BIGINT NOT NULL REFERENCES regulations(id),
  accepted_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE(soldier_id, regulation_id)
);

-- ---------------------------------------------------------------------------
-- 6) REGISTRATIONS - dang ky nguoi + may (§4.1)
-- ---------------------------------------------------------------------------
CREATE TABLE registrations (
  id                    BIGSERIAL PRIMARY KEY,
  soldier_id            BIGINT NOT NULL REFERENCES soldiers(id),
  device_id             BIGINT NOT NULL REFERENCES devices(id),
  photo_url             VARCHAR(500),           -- anh chan dung chup tai cho
  roster_match          BOOLEAN NOT NULL DEFAULT FALSE,
  roster_mismatch_note  VARCHAR(500),           -- neu khong khop
  status                registration_status NOT NULL DEFAULT 'PENDING',
  reject_reason         VARCHAR(500),
  approved_by           BIGINT REFERENCES officers(id),
  approved_at           TIMESTAMPTZ,
  created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_registrations_status ON registrations(status);
CREATE INDEX idx_registrations_soldier ON registrations(soldier_id);
CREATE INDEX idx_registrations_unit_pending
  ON registrations(status) WHERE status IN ('PENDING','ROSTER_MISMATCH');

-- ---------------------------------------------------------------------------
-- 7) ROSTER IMPORT - file quan so Excel + bien dong (§4.1, §4.5)
-- ---------------------------------------------------------------------------
CREATE TABLE roster_imports (
  id                   BIGSERIAL PRIMARY KEY,
  file_name            VARCHAR(255) NOT NULL,
  imported_by          BIGINT NOT NULL REFERENCES officers(id),
  total_records        INT NOT NULL DEFAULT 0,
  new_count            INT NOT NULL DEFAULT 0,
  removed_count        INT NOT NULL DEFAULT 0,
  changed_unit_count   INT NOT NULL DEFAULT 0,
  status               VARCHAR(20) NOT NULL DEFAULT 'DONE',
  note                 TEXT,
  imported_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE roster_changes (
  id            BIGSERIAL PRIMARY KEY,
  import_id     BIGINT NOT NULL REFERENCES roster_imports(id) ON DELETE CASCADE,
  soldier_id    BIGINT REFERENCES soldiers(id),
  service_number VARCHAR(50) NOT NULL,
  change_type   roster_change_type NOT NULL,
  old_unit_id   BIGINT REFERENCES units(id),
  new_unit_id   BIGINT REFERENCES units(id),
  processed     BOOLEAN NOT NULL DEFAULT FALSE,
  processed_at  TIMESTAMPTZ,
  created_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_roster_changes_import ON roster_changes(import_id);
CREATE INDEX idx_roster_changes_unprocessed ON roster_changes(processed) WHERE processed = FALSE;

-- ---------------------------------------------------------------------------
-- 8) BLOCK DOMAINS + VERSIONS (A-08)
-- ---------------------------------------------------------------------------
CREATE TABLE block_domains (
  id            BIGSERIAL PRIMARY KEY,
  domain        VARCHAR(255) NOT NULL,
  category      block_category NOT NULL,
  status        block_status NOT NULL DEFAULT 'PENDING',
  proposed_by   BIGINT REFERENCES officers(id),
  proposed_note VARCHAR(500),
  approved_by   BIGINT REFERENCES officers(id),
  approved_at   TIMESTAMPTZ,
  version_added INT,                             -- version blocklist dau tien chua domain
  created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX uq_block_domains ON block_domains(lower(domain));
CREATE INDEX idx_block_domains_cat_status ON block_domains(category, status);

CREATE TABLE blocklist_versions (
  id             BIGSERIAL PRIMARY KEY,
  version        INT UNIQUE NOT NULL,
  diff_json      JSONB,                         -- {added:[...], removed:[...], changed:[...]}
  published_by   BIGINT REFERENCES officers(id),
  published_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_blocklist_versions_version ON blocklist_versions(version DESC);

-- ---------------------------------------------------------------------------
-- 9) APP VERSIONS - phat hanh APK noi bo (§4.2)
-- ---------------------------------------------------------------------------
CREATE TABLE app_versions (
  id             BIGSERIAL PRIMARY KEY,
  version_code   INT NOT NULL,
  version_name   VARCHAR(50) NOT NULL,
  file_url       VARCHAR(500) NOT NULL,
  checksum_sha256 VARCHAR(64) NOT NULL,
  release_notes  TEXT,
  mandatory      BOOLEAN NOT NULL DEFAULT FALSE,
  published_by   BIGINT REFERENCES officers(id),
  published_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE(version_code)
);

-- ---------------------------------------------------------------------------
-- 10) WEEKEND WINDOWS - khung cuoi tuan + ngoai le / huy (§4.2)
-- ---------------------------------------------------------------------------
CREATE TABLE weekend_windows (
  id          BIGSERIAL PRIMARY KEY,
  unit_id     BIGINT REFERENCES units(id),     -- NULL = ap dung toan he thong
  kind        weekend_kind NOT NULL DEFAULT 'REGULAR',
  start_at    TIMESTAMPTZ NOT NULL,
  end_at      TIMESTAMPTZ NOT NULL,
  reason      VARCHAR(500),
  active      BOOLEAN NOT NULL DEFAULT TRUE,
  created_by  BIGINT REFERENCES officers(id),
  created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
  updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
  CHECK (end_at > start_at)
);
CREATE INDEX idx_weekend_unit_time ON weekend_windows(unit_id, start_at, end_at) WHERE active = TRUE;

-- ---------------------------------------------------------------------------
-- 11) HEARTBEATS - 5 phut/lan trong khung (A-14)
-- ---------------------------------------------------------------------------
CREATE TABLE heartbeats (
  id                 BIGSERIAL PRIMARY KEY,
  device_id          BIGINT NOT NULL REFERENCES devices(id) ON DELETE CASCADE,
  battery            INT,
  network_type       VARCHAR(20),
  app_version        VARCHAR(20),
  blocklist_version  INT,
  vpn_status         VARCHAR(20),               -- ON / OFF / UNKNOWN
  admin_status       VARCHAR(20),               -- ON / OFF / UNKNOWN
  received_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_heartbeats_device_time ON heartbeats(device_id, received_at DESC);

-- ---------------------------------------------------------------------------
-- 12) EVENTS - su kien vi pham / can thiep / ghi nhan (§5.2)
-- ---------------------------------------------------------------------------
CREATE TABLE events (
  id          BIGSERIAL PRIMARY KEY,
  event_code  VARCHAR(100) UNIQUE NOT NULL,     -- client sinh, chong trung (A-15)
  soldier_id  BIGINT REFERENCES soldiers(id),
  device_id   BIGINT REFERENCES devices(id),
  event_type  event_type NOT NULL,
  severity    severity_level NOT NULL,
  source      event_source NOT NULL DEFAULT 'APP',
  domain      VARCHAR(255),                     -- ten mien bi chan (neu co)
  category    block_category,                   -- nhom (neu la vi pham web)
  occurred_at TIMESTAMPTZ NOT NULL,
  received_at TIMESTAMPTZ NOT NULL DEFAULT now(),
  detail_json JSONB,                            -- pin, rule context, ...
  processed   BOOLEAN NOT NULL DEFAULT FALSE,   -- da xu ly tao alert chua
  processed_at TIMESTAMPTZ
);
CREATE INDEX idx_events_soldier_time ON events(soldier_id, occurred_at DESC);
CREATE INDEX idx_events_device_time ON events(device_id, occurred_at DESC);
CREATE INDEX idx_events_type_time ON events(event_type, occurred_at DESC);
CREATE INDEX idx_events_unprocessed ON events(processed) WHERE processed = FALSE;
CREATE INDEX idx_events_severity_time ON events(severity, occurred_at DESC);

-- ---------------------------------------------------------------------------
-- 13) ALERTS - canh bao do / vang + ack + nhac lai (§5.3, A-19)
-- ---------------------------------------------------------------------------
CREATE TABLE alerts (
  id              BIGSERIAL PRIMARY KEY,
  event_id        BIGINT NOT NULL REFERENCES events(id),
  soldier_id      BIGINT NOT NULL REFERENCES soldiers(id),
  device_id       BIGINT REFERENCES devices(id),
  severity        severity_level NOT NULL CHECK (severity IN ('RED','YELLOW')),
  status          alert_status NOT NULL DEFAULT 'NEW',
  assigned_unit_id BIGINT REFERENCES units(id),
  assigned_to     BIGINT REFERENCES officers(id),     -- CB1
  escalated_to    BIGINT REFERENCES officers(id),     -- CB2 sau 30 phut
  escalated_at    TIMESTAMPTZ,
  acked_at        TIMESTAMPTZ,
  resolved_at     TIMESTAMPTZ,
  created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_alerts_status_severity ON alerts(status, severity, created_at DESC);
CREATE INDEX idx_alerts_assigned ON alerts(assigned_to, status);
CREATE INDEX idx_alerts_escalation ON alerts(status, created_at)
  WHERE status IN ('NEW','ACKED');
CREATE INDEX idx_alerts_soldier ON alerts(soldier_id, created_at DESC);

CREATE TABLE alert_acks (
  id                BIGSERIAL PRIMARY KEY,
  alert_id          BIGINT NOT NULL REFERENCES alerts(id) ON DELETE CASCADE,
  officer_id        BIGINT NOT NULL REFERENCES officers(id),
  acked_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
  confiscated_at    TIMESTAMPTZ,                -- thoi diem thu may
  handling_form     VARCHAR(255),               -- hinh thuc xu ly theo quy che
  handling_note     TEXT,
  is_false_positive BOOLEAN NOT NULL DEFAULT FALSE  -- danh dau "chan nham"
);
CREATE INDEX idx_alert_acks_alert ON alert_acks(alert_id);

CREATE TABLE alert_notifications (
  id                BIGSERIAL PRIMARY KEY,
  alert_id          BIGINT NOT NULL REFERENCES alerts(id) ON DELETE CASCADE,
  officer_id        BIGINT NOT NULL REFERENCES officers(id),
  type              notification_type NOT NULL,
  title             VARCHAR(255),
  body              TEXT,
  payload_json      JSONB,
  sent_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
  delivered_at      TIMESTAMPTZ,
  read_at           TIMESTAMPTZ,                -- "Da nhan"
  remind_at         TIMESTAMPTZ,                -- nhac lai sau 5 phut
  remind_count      INT NOT NULL DEFAULT 0
);
CREATE INDEX idx_alert_notif_officer ON alert_notifications(officer_id, read_at);
CREATE INDEX idx_alert_notif_remind ON alert_notifications(remind_at)
  WHERE read_at IS NULL AND remind_at IS NOT NULL;

-- ---------------------------------------------------------------------------
-- 14) REMOVAL REQUESTS - de nghi go app (§4.3)
-- ---------------------------------------------------------------------------
CREATE TABLE removal_requests (
  id              BIGSERIAL PRIMARY KEY,
  soldier_id      BIGINT NOT NULL REFERENCES soldiers(id),
  device_id       BIGINT NOT NULL REFERENCES devices(id),
  reason          removal_reason NOT NULL,
  note            VARCHAR(500),
  status          removal_status NOT NULL DEFAULT 'PENDING',
  requested_by    BIGINT NOT NULL REFERENCES officers(id),  -- CB1
  approved_by     BIGINT REFERENCES officers(id),           -- CB2 hoac QT
  rejected_reason VARCHAR(500),
  decided_at      TIMESTAMPTZ,
  applied_at      TIMESTAMPTZ,                  -- app nhan lenh "ket thuc quan ly"
  completed_at    TIMESTAMPTZ,                  -- QN da go app
  created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_removal_status ON removal_requests(status);
CREATE INDEX idx_removal_soldier ON removal_requests(soldier_id, created_at DESC);

-- ---------------------------------------------------------------------------
-- 15) AUDIT LOGS - nhat ky thao tac can bo (§2)
-- ---------------------------------------------------------------------------
CREATE TABLE audit_logs (
  id           BIGSERIAL PRIMARY KEY,
  actor_id     BIGINT REFERENCES officers(id),
  actor_role   user_role,
  action       VARCHAR(100) NOT NULL,
  target_type  VARCHAR(50),
  target_id    BIGINT,
  detail_json  JSONB,
  ip_address   VARCHAR(45),
  user_agent   VARCHAR(500),
  created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_audit_actor_time ON audit_logs(actor_id, created_at DESC);
CREATE INDEX idx_audit_target ON audit_logs(target_type, target_id);
CREATE INDEX idx_audit_time ON audit_logs(created_at DESC);

-- ---------------------------------------------------------------------------
-- 16) QUARTERLY REPORTS - bao cao quy (§4.6)
-- ---------------------------------------------------------------------------
CREATE TABLE quarterly_reports (
  id                BIGSERIAL PRIMARY KEY,
  quarter_num       INT NOT NULL CHECK (quarter_num BETWEEN 1 AND 4),
  year              INT NOT NULL,
  unit_id           BIGINT REFERENCES units(id),     -- NULL = toan he thong
  period_start      TIMESTAMPTZ NOT NULL,
  period_end        TIMESTAMPTZ NOT NULL,
  install_rate      NUMERIC(5,2),                    -- %
  summary_json      JSONB,                           -- alert counts, top domains, ...
  file_excel_url    VARCHAR(500),
  file_pdf_url      VARCHAR(500),
  generated_by      BIGINT REFERENCES officers(id),
  generated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
  UNIQUE(year, quarter_num, unit_id)
);
CREATE INDEX idx_reports_unit_period ON quarterly_reports(unit_id, year DESC, quarter_num DESC);

-- ============================================================================
-- SEED DATA (dev)
-- ============================================================================

-- Cay don vi mau
INSERT INTO units (code, name, level, parent_id, path) VALUES
  ('QK',  'Quan khu',     'REGION',   NULL, '1'),
  ('TD1', 'Trung doan 1','REGIMENT', 1,    '1.1'),
  ('TB1', 'Tieu doan 1', 'BATTALION',2,    '1.1.1'),
  ('DD1', 'Dai doi 1',   'COMPANY',  3,    '1.1.1.1'),
  ('DD2', 'Dai doi 2',   'COMPANY',  3,    '1.1.1.2');

-- Can bo mau
-- Mat khau: Admin@12345 (BCrypt hash ben duoi)
INSERT INTO officers (username, password_hash, full_name, role, unit_id, otp_secret)
VALUES
  ('admin',    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'Quan tri he thong', 'QT',  NULL, 'JBSWY3DPEHPK3PXP'),
  ('cb2_demo', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'CB tieu doan 1',    'CB2', 3,    'KRSXG5CTMVRXEZLU'),
  ('cb1_demo', '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'CB dai doi 1',      'CB1', 4,    'MFRGGZDFMZTWQ2LK'),
  ('cb1_demo2','$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', 'CB dai doi 2',      'CB1', 5,    'GEZDGNBVGY3TQOJQ');

-- Quy che mau
INSERT INTO regulations (version, title, content, effective_from)
VALUES ('v1.0', 'Quy che su dung dien thoai quan nhan',
        'Noi dung quy che mau. QN phai doc het va tich dong y truoc khi dang ky.',
        now());

-- Khung cuoi tuan mac dinh toan he thong (T7 00:00 - CN 23:59 tuan nay)
-- Trong thuc te se co cron tao hang tuan; o day seed 1 khung mau
INSERT INTO weekend_windows (unit_id, kind, start_at, end_at, reason)
VALUES (NULL, 'REGULAR',
        date_trunc('week', now()) + INTERVAL '5 days',              -- Thu Bay 00:00
        date_trunc('week', now()) + INTERVAL '7 days' - INTERVAL '1 second', -- CN 23:59:59
        'Khung cuoi tuan mac dinh');

-- Phien ban app
INSERT INTO app_versions (version_code, version_name, file_url, checksum_sha256, release_notes)
VALUES (1, '1.0.0', '/apk/app-release-1.0.0.apk',
        '0000000000000000000000000000000000000000000000000000000000000000',
        'Ban demo');

-- Danh sach chan mau (chi vai domain vi du)
INSERT INTO block_domains (domain, category, status) VALUES
  ('example-gambling.vn', 'GAMBLING', 'ACTIVE'),
  ('example-betting.vn',  'BETTING',  'ACTIVE'),
  ('example-scam.vn',     'SCAM',     'ACTIVE'),
  ('example-drug.vn',     'DRUG',     'ACTIVE');

INSERT INTO blocklist_versions (version, diff_json)
VALUES (1, '{"added":["example-gambling.vn","example-betting.vn","example-scam.vn","example-drug.vn"],"removed":[]}'::jsonb);