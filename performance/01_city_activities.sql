\set ON_ERROR_STOP on
\pset pager off

BEGIN ISOLATION LEVEL REPEATABLE READ;

SELECT city_id AS test_city_id
FROM activities
WHERE cancelled_at IS NULL
  AND starts_at > CURRENT_TIMESTAMP
GROUP BY city_id
ORDER BY count(*) DESC, city_id
LIMIT 1
\gset

\echo Город для замеров: :test_city_id

PREPARE city_activities(bigint) AS
SELECT id, title, starts_at
FROM activities
WHERE city_id = $1
  AND cancelled_at IS NULL
  AND starts_at > CURRENT_TIMESTAMP
ORDER BY starts_at, id
LIMIT 20;

\o /dev/null
EXECUTE city_activities(:test_city_id);
\o

\echo === ДО ДОБАВЛЕНИЯ ИНДЕКСА ===
EXPLAIN (ANALYZE, BUFFERS) EXECUTE city_activities(:test_city_id);

CREATE INDEX idx_bench_activities_city_starts_id
ON activities (city_id, starts_at, id)
WHERE cancelled_at IS NULL;

\o /dev/null
EXECUTE city_activities(:test_city_id);
\o

\echo === ПОСЛЕ ДОБАВЛЕНИЯ ИНДЕКСА ===
EXPLAIN (ANALYZE, BUFFERS) EXECUTE city_activities(:test_city_id);

DEALLOCATE city_activities;
ROLLBACK;
