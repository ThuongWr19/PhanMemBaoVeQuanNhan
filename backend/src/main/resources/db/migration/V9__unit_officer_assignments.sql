-- ============================================================================
-- V9: Bảng gán CB1 cố định cho từng đơn vị
-- ============================================================================

-- 1) Bảng mapping
CREATE TABLE IF NOT EXISTS unit_officer_assignments (
    id BIGSERIAL PRIMARY KEY,
    unit_id BIGINT NOT NULL REFERENCES units(id) ON DELETE CASCADE,
    officer_id BIGINT NOT NULL REFERENCES officers(id) ON DELETE CASCADE,
    is_primary BOOLEAN NOT NULL DEFAULT TRUE,  -- TRUE = CB1 chính (duy nhất per unit)
    note VARCHAR(255),
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    assigned_by BIGINT REFERENCES officers(id),
    -- Ràng buộc: mỗi đơn vị chỉ có 1 CB1 chính
    CONSTRAINT uq_primary_per_unit UNIQUE (unit_id, is_primary)
);

-- 2) Index cho query nhanh
CREATE INDEX idx_uoa_unit_primary ON unit_officer_assignments(unit_id) WHERE is_primary = TRUE;
CREATE INDEX idx_uoa_officer ON unit_officer_assignments(officer_id);

-- 3) Seed dữ liệu ban đầu: gán cb1_demo (ID=3) cho đơn vị 4 (Dai doi 1)
-- Dùng ON CONFLICT để không lỗi nếu chạy lại
INSERT INTO unit_officer_assignments (unit_id, officer_id, is_primary, note, assigned_by)
VALUES (4, 3, TRUE, 'Gán mặc định cho đơn vị 4', 1)
ON CONFLICT (unit_id, is_primary) WHERE is_primary = TRUE DO NOTHING;

-- 4) Seed cho đơn vị 5 nếu có (tùy chọn)
-- INSERT INTO unit_officer_assignments (unit_id, officer_id, is_primary, note, assigned_by)
-- VALUES (5, 3, TRUE, 'Gán mặc định cho đơn vị 5', 1)
-- ON CONFLICT (unit_id, is_primary) WHERE is_priority = TRUE DO NOTHING;