-- Seed thêm domains + publish version 2
INSERT INTO block_domains (domain, category, status, version_added) VALUES
  ('vn88.com',         'GAMBLING', 'ACTIVE', 2),
  ('w88.com',          'GAMBLING', 'ACTIVE', 2),
  ('fb88.com',         'GAMBLING', 'ACTIVE', 2),
  ('m88.com',          'GAMBLING', 'ACTIVE', 2),
  ('188bet.com',       'BETTING',  'ACTIVE', 2),
  ('dafabet.com',      'BETTING',  'ACTIVE', 2),
  ('fun88.com',        'BETTING',  'ACTIVE', 2),
  ('123b.com',         'BETTING',  'ACTIVE', 2),
  ('lua-dao-abc.vn',   'SCAM',     'ACTIVE', 2),
  ('ma-tuy-xyz.vn',    'DRUG',     'ACTIVE', 2)
ON CONFLICT DO NOTHING;

INSERT INTO blocklist_versions (version, diff_json) VALUES
  (2, '{"added":["vn88.com","w88.com","fb88.com","m88.com","188bet.com","dafabet.com","fun88.com","123b.com","lua-dao-abc.vn","ma-tuy-xyz.vn"],"removed":[]}'::jsonb)
ON CONFLICT (version) DO NOTHING;