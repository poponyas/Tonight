\if :{?meeting_count}
\else
\set meeting_count 250
\endif

BEGIN;

CREATE TEMP TABLE test_data_settings (
    meeting_count INTEGER NOT NULL CHECK (meeting_count > 0)
) ON COMMIT DROP;
INSERT INTO test_data_settings VALUES (:meeting_count);

DO $$
BEGIN
    IF NOT EXISTS (SELECT FROM cities)
        OR NOT EXISTS (
            SELECT FROM interests i
            JOIN categories c ON c.id = i.category_id
            WHERE c.is_active AND i.is_active
        ) THEN
        RAISE EXCEPTION
            'Load cities and active categories and interests first';
    END IF;
END;
$$;

CREATE TEMP TABLE test_cities ON COMMIT DROP AS
SELECT id,
       row_number() OVER (ORDER BY id) AS number
FROM cities;

CREATE TEMP TABLE test_interests ON COMMIT DROP AS
SELECT i.id,
       i.category_id,
       row_number() OVER (ORDER BY i.id) AS number
FROM interests AS i
JOIN categories AS c ON c.id = i.category_id
WHERE i.is_active AND c.is_active;

CREATE TEMP TABLE test_users ON COMMIT DROP AS
SELECT n,
       gen_random_uuid() AS id,
       'fixture-' || n || '@example.test' AS email
FROM test_data_settings, generate_series(1, meeting_count * 4) AS n;

INSERT INTO users (id, email, password_hash, created_at)
SELECT id,
       email,
       'test-hash',
       now() - interval '100 days'
FROM test_users;

INSERT INTO profiles (user_id, display_name, city_id, updated_at)
SELECT u.id,
       'Участник ' || u.n,
       c.id,
       now() - interval '100 days'
FROM test_users u
JOIN test_cities c
    ON c.number =
        (((u.n - 1) / 4) % (select count(*) from test_cities)) + 1;

INSERT INTO user_interests (user_id, interest_id, created_at)
SELECT u.id,
       i.id,
       now() - interval '100 days'
FROM test_users u
JOIN test_interests i
    ON i.number = ((u.n - 1) % (SELECT count(*) FROM test_interests)) + 1;

CREATE TEMP TABLE test_activities ON COMMIT DROP AS
SELECT n,
       'Тестовая встреча ' || n AS title,
       now() + (n % 120 - 60) * interval '1 day' AS starts_at,
       now() + (n % 120 - 90) * interval '1 day' - interval '1 hour' AS created_at,
       n % 5 = 0 AS cancelled,
       n % 3 = 0 AND n % 5 <> 0 AND n % 2 = 0 AS has_rejoin
FROM test_data_settings, generate_series(1, meeting_count) AS n;

INSERT INTO activities (
    organizer_id, category_id, city_id, title, location_text,
    starts_at, ends_at, capacity, cancelled_at, cancellation_reason,
    created_at, updated_at
)
SELECT u.id,
       i.category_id,
       c.id,
       a.title,
       'Место встречи ' || a.n,
       a.starts_at,
       a.starts_at + interval '2 hours',
       2 + a.n % 3,
       CASE WHEN a.cancelled THEN a.created_at + interval '5 days' END,
       CASE WHEN a.cancelled THEN 'organizer_cancelled' END,
       a.created_at,
       CASE
           WHEN a.cancelled THEN a.created_at + interval '5 days'
           ELSE a.created_at
       END
FROM test_activities a
JOIN test_users u ON u.n = (a.n - 1) * 4 + 1
JOIN test_cities c
    ON c.number = ((a.n - 1) % (SELECT count(*) FROM test_cities)) + 1
JOIN test_interests i
    ON i.number = ((a.n - 1) % (SELECT count(*) FROM test_interests)) + 1;

INSERT INTO activity_interests (activity_id, interest_id)
SELECT a.id,
       i.id
FROM test_activities t
JOIN test_users u ON u.n = (t.n - 1) * 4 + 1
JOIN activities a ON a.organizer_id = u.id
JOIN test_interests i
    ON i.number = ((t.n - 1) % (SELECT count(*) FROM test_interests)) + 1;

INSERT INTO registrations (
    activity_id, user_id, state, created_at, waitlisted_at,
    confirmed_at, cancelled_at, cancellation_reason
)
SELECT a.id,
       u.id,
       CASE
           WHEN t.cancelled OR (t.has_rejoin AND p.position = 2) THEN 'cancelled'
           WHEN p.position = 4 AND a.capacity < 4 AND NOT t.has_rejoin THEN 'waitlisted'
           ELSE 'confirmed'
       END,
       t.created_at + p.position * interval '1 hour',
       CASE
           WHEN p.position = 4 AND a.capacity < 4
               THEN t.created_at + p.position * interval '1 hour'
       END,
       CASE
           WHEN t.has_rejoin AND p.position = 4 THEN t.created_at + interval '5 hours'
           WHEN p.position <> 4 OR a.capacity = 4
               THEN t.created_at + p.position * interval '1 hour'
       END,
       CASE
           WHEN t.cancelled THEN t.created_at + interval '5 days'
           WHEN t.has_rejoin AND p.position = 2 THEN t.created_at + interval '5 hours'
       END,
       CASE
           WHEN t.cancelled THEN 'activity_cancelled'
           WHEN t.has_rejoin AND p.position = 2 THEN 'user_left'
       END
FROM test_activities t
JOIN test_users organizer ON organizer.n = (t.n - 1) * 4 + 1
JOIN activities a ON a.organizer_id = organizer.id
CROSS JOIN generate_series(1, 4) AS p(position)
JOIN test_users u ON u.n = (t.n - 1) * 4 + p.position
WHERE p.position <= a.capacity OR p.position = 4;

INSERT INTO registrations (activity_id, user_id, state, created_at, waitlisted_at)
SELECT a.id,
       u.id,
       'waitlisted',
       t.created_at + interval '6 hours',
       t.created_at + interval '6 hours'
FROM test_activities t
JOIN test_users organizer ON organizer.n = (t.n - 1) * 4 + 1
JOIN activities a ON a.organizer_id = organizer.id
JOIN test_users u ON u.n = (t.n - 1) * 4 + 2
WHERE t.has_rejoin;

COMMIT;
