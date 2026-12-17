\set ON_ERROR_STOP on
\pset pager off

BEGIN;

CREATE TEMP TABLE bench_activity_input ON COMMIT DROP AS
SELECT organizer_id, category_id, city_id
FROM activities
WHERE cancelled_at IS NULL
ORDER BY id
LIMIT 10000;

CREATE TEMP TABLE bench_inserted_activities (
    id bigint,
    organizer_id uuid,
    created_at timestamptz
) ON COMMIT DROP;

SELECT count(*) AS rows_per_batch FROM bench_activity_input;

PREPARE bench_insert_activities AS
WITH inserted AS (
    INSERT INTO activities (
        organizer_id, category_id, city_id, title,
        location_text, starts_at, capacity
    )
    SELECT organizer_id, category_id, city_id,
           'Замер вставки', 'Тестовая площадка',
           CURRENT_TIMESTAMP + interval '1 day', 10
    FROM bench_activity_input
    RETURNING id, organizer_id, created_at
)
INSERT INTO bench_inserted_activities (id, organizer_id, created_at)
SELECT id, organizer_id, created_at
FROM inserted;

PREPARE bench_insert_registrations AS
INSERT INTO registrations (
    activity_id, user_id, state, created_at, confirmed_at
)
SELECT id, organizer_id, 'confirmed', created_at, created_at
FROM bench_inserted_activities;

\echo === ВСТАВКА С ТЕКУЩИМИ ИНДЕКСАМИ ===
SELECT step.command
FROM generate_series(1, 5) AS run(trial)
CROSS JOIN unnest(ARRAY[
    'SAVEPOINT write_trial',
    'EXPLAIN (ANALYZE, BUFFERS, WAL) EXECUTE bench_insert_activities',
    'EXPLAIN (ANALYZE, BUFFERS, WAL) EXECUTE bench_insert_registrations',
    'ROLLBACK TO SAVEPOINT write_trial',
    'RELEASE SAVEPOINT write_trial'
]) WITH ORDINALITY AS step(command, position)
ORDER BY run.trial, step.position
\gexec

CREATE INDEX idx_bench_activities_city_starts_id
ON activities (city_id, starts_at, id)
WHERE cancelled_at IS NULL;

CREATE INDEX idx_bench_registrations_user_created_id
ON registrations (user_id, created_at DESC, id DESC)
WHERE state IN ('confirmed', 'waitlisted');

CREATE INDEX idx_bench_registrations_activity_confirmed
ON registrations (activity_id, confirmed_at, id)
WHERE state = 'confirmed';

\echo === ВСТАВКА С ДОПОЛНИТЕЛЬНЫМИ ИНДЕКСАМИ ===
SELECT step.command
FROM generate_series(1, 5) AS run(trial)
CROSS JOIN unnest(ARRAY[
    'SAVEPOINT write_trial',
    'EXPLAIN (ANALYZE, BUFFERS, WAL) EXECUTE bench_insert_activities',
    'EXPLAIN (ANALYZE, BUFFERS, WAL) EXECUTE bench_insert_registrations',
    'ROLLBACK TO SAVEPOINT write_trial',
    'RELEASE SAVEPOINT write_trial'
]) WITH ORDINALITY AS step(command, position)
ORDER BY run.trial, step.position
\gexec

DEALLOCATE bench_insert_activities;
DEALLOCATE bench_insert_registrations;
ROLLBACK;
