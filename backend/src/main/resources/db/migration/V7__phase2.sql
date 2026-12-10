-- 1) Xóa khung REGULAR toàn hệ thống do seed V1 tạo theo múi giờ DB (UTC).
--    WeekendScheduleService sẽ tự sinh lại đúng múi giờ Asia/Ho_Chi_Minh.
--    Không đụng khung riêng theo đơn vị và khung ngoại lệ.
DELETE FROM weekend_windows WHERE kind = 'REGULAR' AND unit_id IS NULL;

-- 2) Ghi nhận quét QR kiểm tra tận nơi (S-05)
CREATE TABLE IF NOT EXISTS field_checks (
    id          BIGSERIAL PRIMARY KEY,
    device_id   BIGINT NOT NULL REFERENCES devices(id) ON DELETE CASCADE,
    officer_id  BIGINT NOT NULL REFERENCES officers(id),
    result      VARCHAR(20) NOT NULL,
    note        VARCHAR(500),
    checked_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_field_checks_device ON field_checks(device_id, checked_at DESC);

-- 3) Chuỗi băm chống sửa nhật ký (S-13, mục 8.1 đặc tả)
ALTER TABLE audit_logs ADD COLUMN IF NOT EXISTS prev_hash VARCHAR(64);

-- 4) Tóm tắt cuối tuần (S-12)
CREATE TABLE IF NOT EXISTS weekend_summaries (
    id           BIGSERIAL PRIMARY KEY,
    unit_id      BIGINT REFERENCES units(id),
    period_start TIMESTAMPTZ NOT NULL,
    period_end   TIMESTAMPTZ NOT NULL,
    stats_json   JSONB NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (unit_id, period_start)
);

-- 5) Index phục vụ job nhắc lại và báo cáo
CREATE INDEX IF NOT EXISTS idx_events_occurred ON events(occurred_at);
CREATE INDEX IF NOT EXISTS idx_alerts_created ON alerts(created_at);