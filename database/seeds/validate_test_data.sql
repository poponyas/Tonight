\set ON_ERROR_STOP on
\if :{?batch}
\else
    \set batch demo
\endif

-- May be run on its own or inside the generator's transaction.
CREATE TEMP TABLE seed_check_config AS SELECT :'batch'::text AS batch;
CREATE TEMP TABLE seed_check_users AS
SELECT u.id, u.email, u.created_at, p.city_id
FROM users u LEFT JOIN profiles p ON p.user_id = u.id
CROSS JOIN seed_check_config cfg
WHERE u.email LIKE 'seed-' || cfg.batch || '--%@example.test';
CREATE UNIQUE INDEX ON seed_check_users (id);
ANALYZE seed_check_users;

CREATE TEMP TABLE seed_check_activities AS
SELECT a.* FROM activities a JOIN seed_check_users u ON u.id = a.organizer_id;
CREATE UNIQUE INDEX ON seed_check_activities (id);
ANALYZE seed_check_activities;

CREATE TEMP TABLE seed_check_registrations AS
SELECT r.* FROM registrations r JOIN seed_check_activities a ON a.id = r.activity_id;
CREATE INDEX ON seed_check_registrations (activity_id, user_id);
ANALYZE seed_check_registrations;

DO $$
BEGIN
    IF EXISTS (SELECT FROM seed_check_config WHERE batch !~ '^[a-z0-9]+(-[a-z0-9]+)*$' OR length(batch) > 32) THEN
        RAISE EXCEPTION 'Invalid seed batch name';
    END IF;
    IF NOT EXISTS (SELECT FROM seed_check_users) THEN
        RAISE EXCEPTION 'No users found for this seed batch';
    END IF;
    IF EXISTS (SELECT FROM cities c WHERE NOT EXISTS (
        SELECT FROM seed_check_users u WHERE u.city_id = c.id
    )) OR EXISTS (SELECT FROM seed_check_users WHERE city_id IS NULL) THEN
        RAISE EXCEPTION 'Missing profiles or cities';
    END IF;
    IF EXISTS (
        SELECT FROM cities c CROSS JOIN categories cat
        WHERE cat.is_active AND NOT EXISTS (
            SELECT FROM seed_check_activities a WHERE a.city_id = c.id AND a.category_id = cat.id
        )
    ) THEN RAISE EXCEPTION 'A city/category combination is empty'; END IF;

    IF EXISTS (
        SELECT FROM seed_check_users u WHERE NOT EXISTS (
            SELECT FROM user_interests ui JOIN interests i ON i.id = ui.interest_id
            JOIN categories c ON c.id = i.category_id
            WHERE ui.user_id = u.id AND i.is_active AND c.is_active
        )
    ) THEN RAISE EXCEPTION 'A generated user has no active interests'; END IF;

    IF EXISTS (
        SELECT FROM seed_check_activities a WHERE NOT EXISTS (
            SELECT FROM activity_interests ai WHERE ai.activity_id = a.id
        )
    ) OR EXISTS (
        SELECT FROM seed_check_activities a JOIN activity_interests ai ON ai.activity_id = a.id
        JOIN interests i ON i.id = ai.interest_id
        WHERE i.category_id <> a.category_id OR NOT i.is_active
    ) THEN RAISE EXCEPTION 'Missing or invalid activity interest'; END IF;

    IF EXISTS (
        SELECT FROM seed_check_activities a
        JOIN seed_check_users u ON u.id = a.organizer_id
        WHERE a.city_id <> u.city_id OR a.created_at < u.created_at
    ) OR EXISTS (
        SELECT FROM seed_check_registrations r
        JOIN seed_check_activities a ON a.id = r.activity_id
        LEFT JOIN seed_check_users u ON u.id = r.user_id
        WHERE u.id IS NULL OR u.city_id <> a.city_id OR r.created_at < a.created_at
           OR r.created_at < u.created_at OR r.created_at >= a.starts_at
    ) THEN RAISE EXCEPTION 'Invalid participant city or registration chronology'; END IF;

    IF EXISTS (
        SELECT FROM seed_check_activities a WHERE NOT EXISTS (
            SELECT FROM seed_check_registrations r WHERE r.activity_id = a.id
            AND r.user_id = a.organizer_id
            AND ((a.cancelled_at IS NULL AND r.state = 'confirmed')
              OR (a.cancelled_at IS NOT NULL AND r.state = 'cancelled'
                  AND r.cancellation_reason = 'activity_cancelled'
                  AND r.cancelled_at = a.cancelled_at))
        )
    ) THEN RAISE EXCEPTION 'Missing organizer registration'; END IF;

    IF EXISTS (
        SELECT FROM seed_check_activities a LEFT JOIN (
            SELECT activity_id, count(*) FILTER (WHERE state = 'confirmed') AS confirmed,
                   count(*) FILTER (WHERE state = 'waitlisted') AS waitlisted
            FROM seed_check_registrations GROUP BY activity_id
        ) counts ON counts.activity_id = a.id
        WHERE counts.confirmed > a.capacity
           OR (counts.waitlisted > 0 AND counts.confirmed <> a.capacity)
           OR (a.cancelled_at IS NOT NULL AND counts.confirmed + counts.waitlisted > 0)
    ) THEN RAISE EXCEPTION 'Capacity, waitlist or cancellation invariant violated'; END IF;

    -- Check historical occupancy too, including departures before rejoining.
    IF EXISTS (
        WITH changes AS (
            SELECT activity_id, confirmed_at AS occurred_at, 1 AS delta
            FROM seed_check_registrations WHERE confirmed_at IS NOT NULL
            UNION ALL
            SELECT activity_id, cancelled_at, -1
            FROM seed_check_registrations WHERE confirmed_at IS NOT NULL AND cancelled_at IS NOT NULL
        ), events AS (
            SELECT activity_id, occurred_at, sum(delta) AS delta
            FROM changes GROUP BY activity_id, occurred_at
        ), occupancy AS (
            SELECT activity_id, sum(delta) OVER (PARTITION BY activity_id ORDER BY occurred_at) AS occupied
            FROM events
        )
        SELECT FROM occupancy o JOIN seed_check_activities a ON a.id = o.activity_id
        WHERE o.occupied > a.capacity OR o.occupied < 0
    ) THEN RAISE EXCEPTION 'Historical capacity exceeded'; END IF;

    IF EXISTS (
        SELECT FROM (
            SELECT a.starts_at, max(COALESCE(a.ends_at, a.starts_at + interval '2 hours')) OVER (
                PARTITION BY r.user_id ORDER BY a.starts_at, a.id
                ROWS BETWEEN UNBOUNDED PRECEDING AND 1 PRECEDING
            ) AS previous_end
            FROM seed_check_registrations r JOIN seed_check_activities a ON a.id = r.activity_id
            WHERE r.state IN ('confirmed', 'waitlisted') AND a.cancelled_at IS NULL
        ) intervals WHERE starts_at <= previous_end
    ) THEN RAISE EXCEPTION 'Overlapping active registrations'; END IF;

    IF EXISTS (
        SELECT FROM (
            SELECT created_at, lag(cancelled_at) OVER (
                PARTITION BY activity_id, user_id ORDER BY created_at, id
            ) AS previous_cancelled_at,
            row_number() OVER (PARTITION BY activity_id, user_id ORDER BY created_at, id) AS episode_no
            FROM seed_check_registrations
        ) episodes WHERE episode_no > 1 AND (previous_cancelled_at IS NULL OR created_at < previous_cancelled_at)
    ) THEN RAISE EXCEPTION 'Overlapping registration episodes'; END IF;

    IF EXISTS (
        SELECT FROM seed_check_activities a JOIN chat_messages m ON m.room_id = a.id
        WHERE m.created_at < a.created_at OR m.created_at > COALESCE(a.ends_at, a.starts_at + interval '2 hours')
           OR NOT EXISTS (
               SELECT FROM seed_check_registrations r WHERE r.activity_id = m.room_id
                 AND r.user_id = m.user_id AND r.confirmed_at <= m.created_at
                 AND (r.cancelled_at IS NULL OR r.cancelled_at > m.created_at)
           )
    ) THEN RAISE EXCEPTION 'Invalid chat message author or chronology'; END IF;

    IF EXISTS (
        SELECT FROM (
            SELECT DISTINCT city_id, category_id FROM seed_check_activities
            EXCEPT
            SELECT DISTINCT a.city_id, a.category_id
            FROM seed_check_activities a JOIN chat_messages m ON m.room_id = a.id
        ) missing_chats
    ) THEN RAISE EXCEPTION 'A city/category combination has no messages'; END IF;

    IF NOT EXISTS (SELECT FROM chat_messages m JOIN seed_check_activities a ON a.id = m.room_id)
       OR NOT EXISTS (SELECT FROM auth_sessions s JOIN seed_check_users u ON u.id = s.user_id)
       OR NOT EXISTS (SELECT FROM password_reset_attempts p JOIN seed_check_users u ON u.id = p.user_id)
       OR NOT EXISTS (SELECT FROM registration_attempts r CROSS JOIN seed_check_config cfg
                      WHERE r.email LIKE 'seed-' || cfg.batch || '--%@example.test')
       OR NOT EXISTS (SELECT FROM idempotency_requests r JOIN seed_check_users u ON u.id = r.user_id)
    THEN RAISE EXCEPTION 'Missing chat or service fixtures'; END IF;

    IF (SELECT count(*) FROM audit_log l JOIN seed_check_activities a ON a.id = l.entity_id
        WHERE l.entity_type = 'activities' AND l.operation = 'INSERT') < (SELECT count(*) FROM seed_check_activities)
       OR (SELECT count(*) FROM audit_log l JOIN seed_check_registrations r ON r.id = l.entity_id
           WHERE l.entity_type = 'registrations' AND l.operation = 'INSERT') < (SELECT count(*) FROM seed_check_registrations)
    THEN RAISE EXCEPTION 'Missing audit history'; END IF;
END $$;

\echo Seed integrity checks passed

SELECT * FROM (
    SELECT 'users' AS table_name, count(*) AS seeded_rows FROM seed_check_users
    UNION ALL SELECT 'profiles', count(*) FROM profiles p JOIN seed_check_users u ON u.id = p.user_id
    UNION ALL SELECT 'cities', count(DISTINCT city_id) FROM seed_check_users
    UNION ALL SELECT 'categories', count(DISTINCT category_id) FROM seed_check_activities
    UNION ALL SELECT 'interests', count(*) FROM interests WHERE is_active
    UNION ALL SELECT 'user_interests', count(*) FROM user_interests i JOIN seed_check_users u ON u.id = i.user_id
    UNION ALL SELECT 'activities', count(*) FROM seed_check_activities
    UNION ALL SELECT 'activity_interests', count(*) FROM activity_interests i JOIN seed_check_activities a ON a.id = i.activity_id
    UNION ALL SELECT 'registrations', count(*) FROM seed_check_registrations
    UNION ALL SELECT 'chat_messages', count(*) FROM chat_messages m JOIN seed_check_activities a ON a.id = m.room_id
    UNION ALL SELECT 'auth_sessions', count(*) FROM auth_sessions s JOIN seed_check_users u ON u.id = s.user_id
    UNION ALL SELECT 'registration_attempts', count(*) FROM registration_attempts r CROSS JOIN seed_check_config cfg
        WHERE r.email LIKE 'seed-' || cfg.batch || '--%@example.test'
    UNION ALL SELECT 'password_reset_attempts', count(*) FROM password_reset_attempts p JOIN seed_check_users u ON u.id = p.user_id
    UNION ALL SELECT 'idempotency_requests', count(*) FROM idempotency_requests r JOIN seed_check_users u ON u.id = r.user_id
    UNION ALL SELECT 'audit_log', count(*) FROM audit_log l JOIN seed_check_activities a ON a.id = l.entity_id WHERE l.entity_type = 'activities'
    UNION ALL SELECT 'audit_log (registrations)', count(*) FROM audit_log l JOIN seed_check_registrations r ON r.id = l.entity_id WHERE l.entity_type = 'registrations'
) counts ORDER BY table_name;

WITH distribution AS (
    SELECT city_id, category_id, count(*) AS activity_count FROM seed_check_activities GROUP BY city_id, category_id
)
SELECT count(*) AS city_category_pairs, min(activity_count) AS min_activities,
       max(activity_count) AS max_activities, round(avg(activity_count), 2) AS avg_activities
FROM distribution;

SELECT state, count(*) AS registrations FROM seed_check_registrations GROUP BY state ORDER BY state;

WITH participants AS (
    SELECT activity_id, count(*) FILTER (WHERE state = 'confirmed') AS confirmed_count
    FROM seed_check_registrations GROUP BY activity_id
)
SELECT min(confirmed_count) AS min_confirmed, max(confirmed_count) AS max_confirmed,
       round(avg(confirmed_count), 2) AS avg_confirmed
FROM participants p JOIN seed_check_activities a ON a.id = p.activity_id WHERE a.cancelled_at IS NULL;

DROP TABLE seed_check_registrations, seed_check_activities, seed_check_users, seed_check_config;
