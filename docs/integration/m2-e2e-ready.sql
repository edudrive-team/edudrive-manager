-- Données synthétiques pour le fournisseur M3 réel. Base de recette uniquement.
DO $$
BEGIN
  IF current_database() NOT LIKE 'edudrive_m2%\_test' ESCAPE '\' THEN
    RAISE EXCEPTION 'Base de recette M2 requise';
  END IF;
END $$;

INSERT INTO lesson_types (id, name, license_category, duration_minutes)
VALUES ('7ea60000-0000-4000-8000-000000000001', 'Historique de recette', 'B', 60)
ON CONFLICT DO NOTHING;

INSERT INTO lessons (
  id, lesson_type_id, type_name, license_category, duration_minutes,
  start_time, end_time, status, student_id, instructor_id, vehicle_id,
  actual_start_time, actual_end_time
)
SELECT gen_random_uuid(), '7ea60000-0000-4000-8000-000000000001',
  'Historique de recette', 'B', 60,
  instant, instant + interval '1 hour', 'COMPLETED',
  'd1000000-0000-4000-8000-000000000011', 'd1000000-0000-4000-8000-000000000004',
  '7ea60000-0000-4000-8000-000000000002', instant, instant + interval '1 hour'
FROM (
  SELECT now() - (n || ' days')::interval AS instant
  FROM generate_series(1, 6) n
) past
WHERE NOT EXISTS (
  SELECT 1 FROM lessons WHERE lesson_type_id = '7ea60000-0000-4000-8000-000000000001'
);

WITH recent AS (
  SELECT id FROM lessons WHERE lesson_type_id = '7ea60000-0000-4000-8000-000000000001'
  ORDER BY start_time DESC LIMIT 1
), inserted AS (
  INSERT INTO assessments (lesson_id, student_id, instructor_id, created_at, general_comment)
  SELECT id, 'd1000000-0000-4000-8000-000000000011',
    'd1000000-0000-4000-8000-000000000004', now(), 'Évaluation de recette'
  FROM recent ON CONFLICT (lesson_id) DO NOTHING RETURNING assessments.id
)
INSERT INTO assessment_items (assessment_id, item_order, competency_id, level)
SELECT inserted.id, row_number() OVER (ORDER BY competencies.id) - 1, competencies.id, 4
FROM inserted CROSS JOIN competencies;

INSERT INTO mock_exams (id, student_id, mode, started_at, expires_at, submitted_at, score_percent, passed)
VALUES ('7ea60000-0000-4000-8000-000000000003', 'd1000000-0000-4000-8000-000000000011',
  'NORMAL', now() - interval '35 minutes', now() - interval '5 minutes',
  now() - interval '10 minutes', 100, true)
ON CONFLICT DO NOTHING;
