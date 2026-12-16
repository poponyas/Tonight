\set ON_ERROR_STOP on
\set batch load01
\timing on

BEGIN;

DO $$
BEGIN
    IF (SELECT count(*) FROM cities) < 2 THEN
        RAISE EXCEPTION 'Для seed_load нужно минимум два города';
    END IF;

    IF (SELECT count(*) FROM categories WHERE is_active) < 2 THEN
        RAISE EXCEPTION 'Для seed_load нужно минимум две активные категории';
    END IF;
END
$$;

CREATE TEMP TABLE load_catalog ON COMMIT DROP AS
SELECT
    ARRAY(SELECT id FROM cities ORDER BY id LIMIT 20) AS city_ids,
    ARRAY(SELECT id FROM categories WHERE is_active ORDER BY id) AS category_ids;

CREATE TEMP TABLE load_users ON COMMIT DROP AS
SELECT i AS user_no, gen_random_uuid() AS user_id
FROM generate_series(1, 10000) AS series(i);

ALTER TABLE load_users ADD PRIMARY KEY (user_no);

INSERT INTO users (id, email, password_hash, created_at)
SELECT user_id,
       format('%s-user-%s@example.test', :'batch', user_no),
       'seed-placeholder',
       now() - interval '365 days'
FROM load_users;

INSERT INTO profiles (user_id, display_name, city_id)
SELECT u.user_id,
       format('Нагрузочный пользователь %s', u.user_no),
       c.city_ids[1 + (u.user_no - 1) % cardinality(c.city_ids)]
FROM load_users AS u
CROSS JOIN load_catalog AS c;

CREATE TEMP TABLE load_activity_plan ON COMMIT DROP AS
SELECT
    i AS activity_no,
    format('%s: встреча %s', :'batch', i) AS title,
    1 + (i - 1) % 10000 AS organizer_no,
    1 + i % 10000 AS participant_no,
    c.city_ids[1 + (i - 1) % cardinality(c.city_ids)] AS city_id,
    c.category_ids[
        1 + ((i - 1) / cardinality(c.city_ids)) % cardinality(c.category_ids)
    ] AS category_id,
    now()
        + CASE
            WHEN i % 4 = 0 THEN -(1 + i % 91)
            ELSE 1 + i % 91
          END * interval '1 day'
        + (i % 24) * interval '1 hour' AS starts_at,
    CASE WHEN i % 10 = 1 THEN 1 ELSE 10 END AS capacity,
    i % 10 = 9 AS is_cancelled,
    i % 5 = 0 AS rejoined
FROM generate_series(1, 100000) AS series(i)
CROSS JOIN load_catalog AS c;

CREATE TEMP TABLE load_activities ON COMMIT DROP AS
WITH inserted AS (
    INSERT INTO activities (
        organizer_id, category_id, city_id, title, location_text,
        starts_at, ends_at, capacity, created_at, cancelled_at, cancellation_reason
    )
    SELECT u.user_id,
           p.category_id,
           p.city_id,
           p.title,
           'Нагрузочная площадка',
           p.starts_at,
           p.starts_at + interval '2 hours',
           p.capacity,
           LEAST(p.starts_at, now()) - interval '30 days',
           CASE WHEN p.is_cancelled
                THEN LEAST(p.starts_at, now()) - interval '26 days' END,
           CASE WHEN p.is_cancelled THEN 'organizer_cancelled' END
    FROM load_activity_plan AS p
    JOIN load_users AS u ON u.user_no = p.organizer_no
    RETURNING id, title, organizer_id, created_at, cancelled_at
)
SELECT a.id,
       a.organizer_id,
       a.created_at,
       a.cancelled_at,
       p.capacity,
       p.rejoined,
       u.user_id AS participant_id
FROM inserted AS a
JOIN load_activity_plan AS p ON p.title = a.title
JOIN load_users AS u ON u.user_no = p.participant_no;

INSERT INTO registrations (
    activity_id, user_id, state, created_at, confirmed_at,
    cancelled_at, cancellation_reason
)
SELECT id,
       organizer_id,
       CASE WHEN cancelled_at IS NULL THEN 'confirmed' ELSE 'cancelled' END,
       created_at,
       created_at,
       cancelled_at,
       CASE WHEN cancelled_at IS NOT NULL THEN 'activity_cancelled' END
FROM load_activities;

INSERT INTO registrations (
    activity_id, user_id, state, created_at, confirmed_at,
    cancelled_at, cancellation_reason
)
SELECT id,
       participant_id,
       'cancelled',
       created_at + interval '1 day',
       created_at + interval '1 day',
       created_at + interval '2 days',
       'user_left'
FROM load_activities
WHERE rejoined AND cancelled_at IS NULL;

INSERT INTO registrations (
    activity_id, user_id, state, created_at, waitlisted_at, confirmed_at
)
SELECT id,
       participant_id,
       CASE WHEN capacity = 1 THEN 'waitlisted' ELSE 'confirmed' END,
       created_at + interval '3 days',
       CASE WHEN capacity = 1 THEN created_at + interval '3 days' END,
       CASE WHEN capacity > 1 THEN created_at + interval '3 days' END
FROM load_activities
WHERE cancelled_at IS NULL;

SELECT
    (SELECT count(*) FROM load_users) AS seeded_users,
    count(*) AS seeded_activities,
    count(DISTINCT a.city_id) AS cities_used,
    count(DISTINCT a.category_id) AS categories_used,
    count(*) FILTER (WHERE a.cancelled_at IS NOT NULL) AS cancelled_activities,
    min(a.starts_at) AS earliest_start,
    max(a.starts_at) AS latest_start
FROM load_activities AS l
JOIN activities AS a ON a.id = l.id;

SELECT r.state, count(*) AS seeded_registrations
FROM registrations AS r
JOIN load_activities AS a ON a.id = r.activity_id
GROUP BY r.state
ORDER BY r.state;

SELECT count(*) AS rejoined_after_leaving
FROM load_activities AS a
JOIN registrations AS old
    ON old.activity_id = a.id
   AND old.user_id = a.participant_id
   AND old.state = 'cancelled'
   AND old.cancellation_reason = 'user_left'
JOIN registrations AS current_registration
    ON current_registration.activity_id = old.activity_id
   AND current_registration.user_id = old.user_id
   AND current_registration.state = 'confirmed'
   AND current_registration.created_at > old.cancelled_at;

COMMIT;

ANALYZE users, profiles, activities, registrations;