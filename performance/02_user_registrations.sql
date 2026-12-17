\set ON_ERROR_STOP on
\pset pager off

BEGIN ISOLATION LEVEL REPEATABLE READ;

SELECT user_id AS test_user_id, count(*) AS active_count
FROM registrations
WHERE state IN ('confirmed', 'waitlisted')
GROUP BY user_id
ORDER BY count(*) DESC, user_id
LIMIT 1
\gset

\echo Пользователь: :test_user_id
\echo Активных записей: :active_count

PREPARE user_registrations(uuid) AS
SELECT id, activity_id, state, created_at
FROM registrations
WHERE user_id = $1
  AND state IN ('confirmed', 'waitlisted')
ORDER BY created_at DESC, id DESC
LIMIT 20;

\o /dev/null
EXECUTE user_registrations(:'test_user_id');
\o

\echo === ДО ДОБАВЛЕНИЯ ИНДЕКСА ===
SELECT format(
    'EXPLAIN (ANALYZE, BUFFERS) EXECUTE user_registrations(%L);',
    :'test_user_id'
)
FROM generate_series(1, 5)
\gexec

CREATE INDEX idx_bench_registrations_user_created_id
ON registrations (user_id, created_at DESC, id DESC)
WHERE state IN ('confirmed', 'waitlisted');

\o /dev/null
EXECUTE user_registrations(:'test_user_id');
\o

\echo === ПОСЛЕ ДОБАВЛЕНИЯ ИНДЕКСА ===
SELECT format(
    'EXPLAIN (ANALYZE, BUFFERS) EXECUTE user_registrations(%L);',
    :'test_user_id'
)
FROM generate_series(1, 5)
\gexec

DEALLOCATE user_registrations;
ROLLBACK;
