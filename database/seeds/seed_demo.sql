\set ON_ERROR_STOP on
\set n 1000

BEGIN;

CREATE TEMP TABLE seed_users ON COMMIT DROP AS
SELECT i, gen_random_uuid() AS user_id
FROM generate_series(1, :n) AS series(i);

INSERT INTO users (id, email, password_hash, created_at)
SELECT user_id,
       format('demo-1000-%s@example.test', i),
       'seed-placeholder',
       now() - interval '90 days'
FROM seed_users;

INSERT INTO profiles (user_id, display_name, city_id)
SELECT u.user_id,
       format('Тестовый пользователь %s', u.i),
       c.id
FROM seed_users AS u
CROSS JOIN (SELECT id FROM cities ORDER BY id LIMIT 1) AS c;


CREATE TEMP TABLE seed_activities ON COMMIT DROP AS
WITH inserted AS (
    INSERT INTO activities (
        organizer_id,
        category_id,
        city_id,
        title,
        location_text,
        starts_at,
        capacity,
        created_at
    )
    SELECT u.user_id,
           cat.id,
           p.city_id,
           format('Демо-встреча %s', u.i),
           'Тестовая площадка',
           CASE
               WHEN u.i % 3 = 0 THEN now() - interval '7 days'
               ELSE now() + interval '7 days'
           END,
           CASE WHEN u.i % 3 = 1 THEN 1 ELSE 10 END,
           now() - interval '30 days'
    FROM seed_users AS u
    JOIN profiles AS p ON p.user_id = u.user_id
    CROSS JOIN (SELECT id FROM categories ORDER BY id LIMIT 1) AS cat
    RETURNING id, organizer_id, created_at
)
SELECT a.id, a.organizer_id, a.created_at, u.i
FROM inserted AS a
JOIN seed_users AS u ON u.user_id = a.organizer_id;


INSERT INTO registrations (
    activity_id, user_id, state, created_at, confirmed_at
)
SELECT id, organizer_id, 'confirmed', created_at, created_at
FROM seed_activities;

INSERT INTO registrations (
    activity_id, user_id, state, created_at, waitlisted_at
)
SELECT a.id,
       u.user_id,
       'waitlisted',
       a.created_at + interval '1 day',
       a.created_at + interval '1 day'
FROM seed_activities AS a
JOIN seed_users AS u ON u.i = (a.i % :n) + 1
WHERE a.i % 3 = 1;

INSERT INTO registrations (
    activity_id,
    user_id,
    state,
    created_at,
    confirmed_at,
    cancelled_at,
    cancellation_reason
)
SELECT a.id,
       u.user_id,
       'cancelled',
       a.created_at + interval '1 day',
       a.created_at + interval '1 day',
       a.created_at + interval '2 days',
       'user_left'
FROM seed_activities AS a
JOIN seed_users AS u ON u.i = (a.i % :n) + 1
WHERE a.i % 3 = 2;

SELECT
    (SELECT count(*) FROM seed_users) AS seeded_users,
    (SELECT count(*)
     FROM profiles AS p
     JOIN seed_users AS u ON u.user_id = p.user_id) AS seeded_profiles,
    (SELECT count(*) FROM seed_activities) AS seeded_activities;

SELECT r.state, count(*) AS seeded_registrations
FROM registrations AS r
JOIN seed_activities AS a ON a.id = r.activity_id
GROUP BY r.state
ORDER BY r.state;

COMMIT;