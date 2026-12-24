-- Lưu họ tên, ngày sinh người đăng ký tự khai, để đối chiếu lại được mỗi khi nhập quân số mới.
-- (soldiers giữ thông tin chính thức, không cho biết người đăng ký đã khai gì.)
ALTER TABLE registrations ADD COLUMN IF NOT EXISTS declared_full_name  VARCHAR(255);
ALTER TABLE registrations ADD COLUMN IF NOT EXISTS declared_birth_date DATE;

-- Hồ sơ cũ bị báo "không có trong quân số": dòng soldiers được tạo từ chính thông tin khai
-- nên lấy lại được. Các hồ sơ cũ khác không rõ đã khai gì, để trống và sẽ không tự đối chiếu lại.
UPDATE registrations r
SET declared_full_name = s.full_name, declared_birth_date = s.birth_date
FROM soldiers s
WHERE s.id = r.soldier_id
  AND r.status = 'ROSTER_MISMATCH'
  AND r.declared_full_name IS NULL
  AND r.roster_mismatch_note LIKE 'Số hiệu %không có trong quân số';

-- Số hiệu trong quân số luôn viết hoa, bỏ khoảng trắng hai đầu; đưa soldiers về cùng dạng.
-- Bỏ qua nhóm bị trùng nhau sau khi chuẩn hóa để không vi phạm UNIQUE.
UPDATE soldiers s
SET service_number = upper(trim(s.service_number)), updated_at = now()
WHERE s.service_number <> upper(trim(s.service_number))
  AND NOT EXISTS (SELECT 1 FROM soldiers o
                  WHERE o.id <> s.id
                    AND upper(trim(o.service_number)) = upper(trim(s.service_number)));
