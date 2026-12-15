INSERT INTO study_group (id, name, active, created_at)
VALUES ('00000000-0000-0000-0000-000000000001', 'Не распределена', TRUE, CURRENT_TIMESTAMP)
ON CONFLICT (name) DO NOTHING;

UPDATE enrollment
SET group_id = (SELECT id FROM study_group WHERE name = 'Не распределена')
WHERE group_id IS NULL;

ALTER TABLE enrollment ALTER COLUMN group_id SET NOT NULL;
