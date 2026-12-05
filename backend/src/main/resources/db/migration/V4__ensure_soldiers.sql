-- V4: Dam bao 6 quan nhan seed luon ton tai.
-- Idempotent: chay nhieu lan khong tao trung (nho UNIQUE service_number).
INSERT INTO soldiers (full_name, service_number, birth_date, rank, position, unit_id, phone) VALUES
  ('Nguyen Van An',   'QN001', '2000-01-15', 'Binh nhat',  'Chien sy',        4, '0901111111'),
  ('Tran Van Binh',   'QN002', '2001-03-20', 'Binh nhi',   'Chien sy',        4, '0902222222'),
  ('Le Hoang Cuong',  'QN003', '1999-07-08', 'Ha si',      'Tieu doi truong', 4, '0903333333'),
  ('Pham Duc Dung',   'QN004', '2000-11-02', 'Binh nhat',  'Chien sy',        5, '0904444444'),
  ('Hoang Van Em',    'QN005', '2002-05-25', 'Binh nhi',   'Chien sy',        5, '0905555555'),
  ('Vu Thi Phuong',   'QN006', '2001-09-12', 'Binh nhat',  'Y ta',            5, '0906666666')
ON CONFLICT (service_number) DO NOTHING;