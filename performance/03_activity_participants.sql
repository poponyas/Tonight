\set ON_ERROR_STOP on
\pset pager off

BEGIN ISOLATION LEVEL REPEATABLE READ;

SELECT r.activity_id AS test_activity_id, count(*) AS confirmed_count
FROM registrations AS r
JOIN users AS u ON u.id = r.user_id AND u.deleted_at IS NULL
JOIN profiles AS p ON p.user_id = u.id
WHERE r.state = 'confirmed'
GROUP BY r.activity_id
ORDER BY count(*) DESC, r.activity_id
LIMIT 1
\gset

\echo Встреча: :test_activity_id
\echo Подтверждённых участников: :confirmed_count

PREPARE activity_participants(bigint) AS
SELECT p.user_id, p.display_name, p.avatar_object_key
FROM registrations AS r
JOIN users AS u ON u.id = r.user_id AND u.deleted_at IS NULL
JOIN profiles AS p ON p.user_id = u.id
WHERE r.activity_id = $1 AND r.state = 'confirmed'
ORDER BY r.confirmed_at, r.id
LIMIT 20 OFFSET 0;

\o /dev/null
EXECUTE activity_participants(:test_activity_id);
\o

\echo === ДО ДОБАВЛЕНИЯ ИНДЕКСА ===
SELECT format(
    'EXPLAIN (ANALYZE, BUFFERS) EXECUTE activity_participants(%s);',
    :'test_activity_id'
)
FROM generate_series(1, 5)
\gexec

CREATE INDEX idx_bench_registrations_activity_confirmed
ON registrations (activity_id, confirmed_at, id)
WHERE state = 'confirmed';

\o /dev/null
EXECUTE activity_participants(:test_activity_id);
\o

\echo === ПОСЛЕ ДОБАВЛЕНИЯ ИНДЕКСА ===
SELECT format(
    'EXPLAIN (ANALYZE, BUFFERS) EXECUTE activity_participants(%s);',
    :'test_activity_id'
)
FROM generate_series(1, 5)
\gexec

DEALLOCATE activity_participants;
ROLLBACK;
