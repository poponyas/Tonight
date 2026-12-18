\set ON_ERROR_STOP on
\timing on

\if :{?mode}
\else
    \set mode demo
\endif
\if :{?batch}
\else
    \set batch :mode
\endif
\if :{?seed}
\else
    \set seed 0.42
\endif

SELECT :'mode' = 'load' AS load_mode \gset
\if :load_mode
    \set default_users 200
    \set default_min 8
    \set default_max 12
    \set default_capacity 30
    \set default_messages 50
\else
    \set default_users 50
    \set default_min 3
    \set default_max 7
    \set default_capacity 20
    \set default_messages 20
\endif
\if :{?users_per_city}
\else
    \set users_per_city :default_users
\endif
\if :{?min_activities}
\else
    \set min_activities :default_min
\endif
\if :{?max_activities}
\else
    \set max_activities :default_max
\endif
\if :{?max_capacity}
\else
    \set max_capacity :default_capacity
\endif
\if :{?max_messages}
\else
    \set max_messages :default_messages
\endif

BEGIN;

-- Serialize generation and reject a reused batch before inserting any rows.
SELECT pg_advisory_xact_lock(hashtextextended('tonight:test-data-seed', 0));

CREATE TEMP TABLE seed_config ON COMMIT DROP AS
SELECT :'mode' AS mode, :'batch' AS batch, :'users_per_city'::integer AS users_per_city,
       :'min_activities'::integer AS min_activities, :'max_activities'::integer AS max_activities,
       :'max_capacity'::integer AS max_capacity, :'max_messages'::integer AS max_messages,
       now() AS reference_time;

DO $$
DECLARE cfg seed_config%ROWTYPE;
BEGIN
    SELECT * INTO cfg FROM seed_config;
    IF cfg.mode NOT IN ('demo', 'load') OR cfg.batch !~ '^[a-z0-9]+(-[a-z0-9]+)*$'
       OR length(cfg.batch) > 32 THEN
        RAISE EXCEPTION 'Invalid mode or batch (use demo/load and a lowercase batch name)';
    END IF;
    IF cfg.min_activities < 3 OR cfg.max_activities < cfg.min_activities
       OR cfg.max_capacity < 2 OR cfg.users_per_city < GREATEST(3, cfg.max_capacity + 7)
       OR cfg.max_messages < 1 THEN
        RAISE EXCEPTION 'Invalid seed sizes: need 3+ activities and capacity + 7 users per city';
    END IF;
    IF NOT EXISTS (SELECT FROM cities) OR NOT EXISTS (SELECT FROM categories WHERE is_active)
       OR EXISTS (SELECT FROM categories c WHERE c.is_active AND NOT EXISTS (
           SELECT FROM interests i WHERE i.category_id = c.id AND i.is_active
       )) THEN
        RAISE EXCEPTION 'Load 001_auth_reference_data.sql first; active categories need active interests';
    END IF;
    IF EXISTS (SELECT FROM users WHERE email LIKE 'seed-' || cfg.batch || '--%@example.test')
       OR EXISTS (SELECT FROM registration_attempts WHERE email LIKE 'seed-' || cfg.batch || '--%@example.test') THEN
        RAISE EXCEPTION 'Batch % already exists; choose a different batch or a fresh test database', cfg.batch;
    END IF;
END $$;

SELECT setseed(:'seed'::double precision);

CREATE TEMP TABLE seed_users ON COMMIT DROP AS
SELECT gen_random_uuid() AS user_id, c.id AS city_id, n AS user_no,
       format('seed-%s--%s-%s@example.test', cfg.batch, c.id, n) AS email,
       (ARRAY['Александр','Мария','Иван','Анна','Дмитрий','Елена','Артём','Софья',
              'Максим','Полина','Михаил','Дарья','Никита','Алина','Роман','Виктория'])[
                  1 + floor(random() * 16)::integer] AS display_name,
       cfg.reference_time - (500 + floor(random() * 500) + cfg.max_activities *
           (SELECT count(*) FROM categories WHERE is_active)) * interval '1 day' AS created_at
FROM cities c CROSS JOIN seed_config cfg
CROSS JOIN LATERAL generate_series(1, cfg.users_per_city) AS n
ORDER BY c.id, n;

CREATE UNIQUE INDEX ON seed_users (city_id, user_no);
CREATE UNIQUE INDEX ON seed_users (user_id);
ANALYZE seed_users;

-- Shared, deliberately public password for isolated demo accounts: TonightDemo2026!
-- Encoded with the application's Argon2id defaults. Never use these accounts in production.
INSERT INTO users (id, email, password_hash, created_at)
SELECT user_id, email,
       '$argon2id$v=19$m=19456,t=2,p=1$VG9uaWdodFNlZWQyMDI2IQ$JNroA+hyNExI6oWGUljPIFpqiixu7LPad7SY06zFGdw',
       created_at
FROM seed_users;

INSERT INTO profiles (user_id, display_name, city_id, bio, updated_at)
SELECT user_id, display_name, city_id,
       (ARRAY['Люблю знакомиться с новыми людьми.', 'Ищу компанию для активного отдыха.',
              'Всегда за интересные встречи!', 'Люблю пробовать новое.',
              'В свободное время выбираюсь на мероприятия.', NULL])[1 + floor(random() * 6)::integer],
       created_at
FROM seed_users;

CREATE TEMP TABLE seed_interests ON COMMIT DROP AS
SELECT i.id, i.category_id, i.name
FROM interests i JOIN categories c ON c.id = i.category_id
WHERE i.is_active AND c.is_active;

-- Random subsets, without duplicate interests for a user.
INSERT INTO user_interests (user_id, interest_id, created_at)
SELECT u.user_id, i.id, u.created_at
FROM seed_users u
CROSS JOIN LATERAL (
    SELECT id FROM seed_interests
    ORDER BY random() + u.user_no * 0.0 + u.city_id * 0.0
    LIMIT 1 + floor(random() * 7)::integer
) i;

-- Every city/category combination receives its own random quota.
CREATE TEMP TABLE seed_quotas ON COMMIT DROP AS
SELECT c.id AS city_id, c.time_zone, cat.id AS category_id, cat.name AS category_name,
       row_number() OVER (PARTITION BY c.id ORDER BY cat.id) AS category_no,
       cfg.min_activities + floor(random() * (cfg.max_activities - cfg.min_activities + 1))::integer AS activity_count
FROM cities c CROSS JOIN categories cat CROSS JOIN seed_config cfg
WHERE cat.is_active;

-- Use disjoint daily slots in each city. Users may attend many meetings, but
-- even the inclusive schedule-conflict check in the application cannot overlap.
CREATE TEMP TABLE seed_activity_plan ON COMMIT DROP AS
WITH numbered AS (
    SELECT q.*, n AS activity_no,
           CASE WHEN n = 1 THEN 'future'
                WHEN n = 2 THEN 'past'
                WHEN n = 3 AND category_no = 1 THEN 'current'
                WHEN random() < 0.65 THEN 'future' ELSE 'past' END AS phase
    FROM seed_quotas q CROSS JOIN LATERAL generate_series(1, q.activity_count) n
), slots AS (
    SELECT *, row_number() OVER (PARTITION BY city_id, phase ORDER BY random()) AS slot_no
    FROM numbered
), dates AS (
    SELECT s.*,
           CASE
               WHEN phase = 'current' THEN cfg.reference_time - interval '30 minutes'
               WHEN phase = 'future' AND slot_no = 1 THEN cfg.reference_time + interval '3 hours'
               ELSE (((cfg.reference_time AT TIME ZONE time_zone)::date
                        + CASE WHEN phase = 'future' THEN slot_no::integer - 1 ELSE -slot_no::integer END)
                       + make_time(10 + floor(random() * 9)::integer, 0, 0)) AT TIME ZONE time_zone
           END AS starts_at,
           2 + floor(random() * (cfg.max_capacity - 1))::integer AS capacity,
           activity_no > 2 AND phase <> 'current' AND random() < 0.10 AS is_cancelled,
           CASE WHEN activity_no = 1 THEN 0.0 ELSE random() END AS fill_draw,
           floor(random() * 4)::integer AS duration_step,
           CASE WHEN activity_no = 1 THEN 1 + floor(random() * cfg.max_messages)::integer
                ELSE floor(random() * (cfg.max_messages + 1))::integer END AS message_count,
           floor(random() * 3)::integer AS left_count,
           random() < 0.25 AS rejoined
    FROM slots s CROSS JOIN seed_config cfg
), counts AS (
    SELECT d.*,
           CASE WHEN fill_draw < 0.30 THEN capacity
                WHEN fill_draw < 0.45 THEN 1
                ELSE 1 + floor(random() * capacity)::integer END AS confirmed_count
    FROM dates d
)
SELECT nextval(pg_get_serial_sequence('activities', 'id')) AS activity_id,
       c.*, CASE WHEN phase = 'future' AND confirmed_count = capacity
                 THEN CASE WHEN activity_no = 1 THEN 1 + floor(random() * 5)::integer
                           ELSE floor(random() * 6)::integer END ELSE 0 END AS waitlisted_count,
       starts_at + (1 + duration_step * 0.5) * interval '1 hour' AS ends_at,
       LEAST(starts_at, cfg.reference_time) - interval '14 days' AS created_at
FROM counts c CROSS JOIN seed_config cfg;

-- Build a random city-local roster once per meeting. Its first member is the organizer.
CREATE TEMP TABLE seed_activities ON COMMIT DROP AS
SELECT a.*, r.members, tags.interest_ids, tags.main_interest,
       CASE WHEN is_cancelled THEN created_at + interval '7 days' END AS cancelled_at
FROM seed_activity_plan a
CROSS JOIN LATERAL (
    SELECT array_agg(user_id ORDER BY draw) AS members
    FROM (
        SELECT u.user_id, random() + a.activity_id * 0.0 AS draw
        FROM seed_users u WHERE u.city_id = a.city_id
        ORDER BY draw, u.user_no
        LIMIT a.confirmed_count + a.waitlisted_count + a.left_count
    ) selected
) r
CROSS JOIN LATERAL (
    SELECT array_agg(id ORDER BY draw) AS interest_ids,
           (array_agg(name ORDER BY draw))[1] AS main_interest
    FROM (
        SELECT id, name, random() + a.activity_id * 0.0 AS draw
        FROM seed_interests WHERE category_id = a.category_id
        ORDER BY draw LIMIT 1 + floor(random() * 3)::integer
    ) selected
) tags;

CREATE UNIQUE INDEX ON seed_activities (activity_id);
ANALYZE seed_activities;

INSERT INTO activities (id, organizer_id, category_id, city_id, title, description,
                        location_text, starts_at, ends_at, capacity, created_at,
                        updated_at, cancelled_at, cancellation_reason)
OVERRIDING SYSTEM VALUE
SELECT activity_id, members[1], category_id, city_id,
       main_interest || (ARRAY[' в хорошей компании', ' — встреча для всех', ' с новыми знакомыми',
                               ' — совместный отдых', ' — собираем компанию'])[1 + floor(random() * 5)::integer],
       (ARRAY['Приглашаем всех желающих. Можно присоединиться в первый раз.',
              'Собираемся небольшой компанией, подробности обсудим в чате.',
              'Будем рады новым участникам. Приходите немного заранее.',
              'Планируем интересно провести время и познакомиться.'])[1 + floor(random() * 4)::integer],
       CASE category_name
           WHEN 'Спорт' THEN 'Спортивная площадка'
           WHEN 'Культура' THEN 'У центрального входа в культурный центр'
           WHEN 'Музыка' THEN 'Концертная площадка'
           WHEN 'Гастрономия' THEN 'Кафе в центре города'
           WHEN 'Киберспорт' THEN 'Компьютерный клуб'
           ELSE (ARRAY['У центрального парка', 'Клуб по интересам', 'Городской общественный центр'])[
               1 + floor(random() * 3)::integer]
       END,
       starts_at, ends_at, capacity, created_at, COALESCE(cancelled_at, created_at), cancelled_at,
       CASE WHEN is_cancelled THEN 'organizer_cancelled' END
FROM seed_activities;

INSERT INTO activity_interests (activity_id, interest_id)
SELECT a.activity_id, i FROM seed_activities a CROSS JOIN LATERAL unnest(a.interest_ids) i;

-- Historical departures (including an optional previous episode before rejoining).
INSERT INTO registrations (activity_id, user_id, state, created_at, confirmed_at,
                           cancelled_at, cancellation_reason)
SELECT a.activity_id, a.members[pos], 'cancelled', times.joined_at,
       times.joined_at, times.joined_at + interval '30 minutes', 'user_left'
FROM seed_activities a
CROSS JOIN LATERAL generate_series(a.confirmed_count + a.waitlisted_count + 1,
                                   cardinality(a.members)) pos
CROSS JOIN LATERAL (
    SELECT a.created_at + (pos - a.confirmed_count - a.waitlisted_count) * interval '1 hour' AS joined_at
) times
UNION ALL
SELECT activity_id, members[2], 'cancelled', created_at + interval '3 hours',
       created_at + interval '3 hours', created_at + interval '3 hours 30 minutes', 'user_left'
FROM seed_activities WHERE rejoined AND confirmed_count > 1;

-- Organizer, active registrations, and cancelled registrations of cancelled meetings.
INSERT INTO registrations (activity_id, user_id, state, created_at, confirmed_at,
                           waitlisted_at, cancelled_at, cancellation_reason)
SELECT a.activity_id, a.members[pos],
       CASE WHEN a.is_cancelled THEN 'cancelled'
            WHEN pos <= a.confirmed_count THEN 'confirmed' ELSE 'waitlisted' END,
       times.joined_at,
       CASE WHEN pos <= a.confirmed_count THEN times.joined_at END,
       CASE WHEN pos > a.confirmed_count THEN times.joined_at END,
       a.cancelled_at, CASE WHEN a.is_cancelled THEN 'activity_cancelled' END
FROM seed_activities a
CROSS JOIN LATERAL generate_series(1, a.confirmed_count + a.waitlisted_count) pos
CROSS JOIN LATERAL (
    SELECT CASE WHEN pos = 1 THEN a.created_at
                ELSE a.created_at + interval '1 day' + pos * interval '1 minute' END AS joined_at
) times;

-- Chat history is chronological and every author is a confirmed participant.
INSERT INTO chat_messages (room_id, user_id, text, created_at)
SELECT a.activity_id, a.members[1 + floor(random() * a.confirmed_count)::integer],
       CASE WHEN random() < 0.30 THEN
           CASE a.category_name
               WHEN 'Спорт' THEN 'Что нужно взять из спортивного инвентаря?'
               WHEN 'Досуг' THEN 'Я могу принести настольную игру.'
               WHEN 'Культура' THEN 'Кто уже был в этом месте?'
               WHEN 'Музыка' THEN 'Какие песни будем слушать?'
               WHEN 'Киберспорт' THEN 'Давайте заранее распределимся по командам.'
               WHEN 'Образование' THEN 'Нужно ли что-нибудь подготовить заранее?'
               WHEN 'Путешествия' THEN 'Что понадобится в дорогу?'
               WHEN 'Общение' THEN 'Буду рад познакомиться со всеми!'
               WHEN 'Творчество' THEN 'Я возьму материалы для занятия.'
               WHEN 'Гастрономия' THEN 'Давайте обсудим, что будем пробовать.'
               ELSE 'Какие планы на встречу?'
           END
       ELSE (ARRAY['Всем привет!','Во сколько лучше подойти?', 'Я планирую прийти немного заранее.',
              'Отлично, до встречи!', 'Кто ещё собирается?', 'Спасибо за организацию!',
              'Давайте уточним место встречи.', 'Я буду!', 'Есть вопросы по встрече?',
              'Хорошо, договорились.'])[1 + floor(random() * 10)::integer] END,
       a.created_at + interval '2 days' + random() *
           (LEAST(a.ends_at, cfg.reference_time) - a.created_at - interval '2 days')
FROM seed_activities a CROSS JOIN seed_config cfg
CROSS JOIN LATERAL generate_series(1, a.message_count) n
WHERE NOT a.is_cancelled
ORDER BY 1, 4;

-- Small, internally consistent fixtures for service tables. Session and OTP hashes
-- are synthetic, so no usable bearer tokens or active recovery codes are created.
INSERT INTO auth_sessions (user_id, token_hash, created_at, expires_at, revoked_at)
SELECT user_id, encode(sha256(convert_to(email || ':session', 'UTF8')), 'hex'),
       now() - interval '15 days', now() - interval '8 days',
       CASE WHEN user_no = 2 THEN now() - interval '10 days' END
FROM seed_users WHERE user_no IN (1, 2);

INSERT INTO registration_attempts (token_hash, email, password_hash, code_hash,
                                  status, created_at, expires_at, code_expires_at,
                                  last_code_sent_at, failed_code_attempts)
SELECT encode(sha256(convert_to(u.email || ':registration', 'UTF8')), 'hex'),
       CASE WHEN u.user_no = 3 THEN u.email ELSE replace(u.email, '@', '-pending@') END,
       account.password_hash, encode(sha256(convert_to(u.email || ':otp', 'UTF8')), 'hex'),
       CASE u.user_no WHEN 1 THEN 'pending' WHEN 2 THEN 'verified' ELSE 'completed' END,
       u.created_at - interval '10 minutes', u.created_at + interval '20 minutes',
       u.created_at + interval '5 minutes', u.created_at - interval '10 minutes', u.user_no - 1
FROM seed_users u JOIN users account ON account.id = u.user_id WHERE u.user_no <= 3;

INSERT INTO password_reset_attempts (user_id, code_hash, failed_code_attempts,
                                   created_at, expires_at, last_code_sent_at, used_at)
SELECT user_id, encode(sha256(convert_to(email || ':reset', 'UTF8')), 'hex'), user_no - 1,
       now() - interval '2 hours', now() - interval '1 hour', now() - interval '2 hours',
       CASE WHEN user_no = 2 THEN now() - interval '90 minutes' END
FROM seed_users WHERE user_no IN (1, 2);

-- The current API does not write idempotency_requests. Seed representative
-- successful operation records for the table, tied to actual generated rows.
INSERT INTO idempotency_requests (user_id, operation, request_key, request_hash,
                                  response_status, response_data, created_at)
SELECT a.members[1], 'create_activity', format('seed-%s-create-%s', cfg.batch, a.activity_id),
       encode(sha256(convert_to(format('seed-create:%s', a.activity_id), 'UTF8')), 'hex'),
       201, jsonb_build_object('id', a.activity_id), a.created_at
FROM seed_activities a CROSS JOIN seed_config cfg
WHERE a.category_no = 1 AND a.activity_no = 1
UNION ALL
SELECT a.members[pos], CASE WHEN pos = 2 THEN 'join_activity' ELSE 'join_waitlist' END,
       format('seed-%s-join-%s-%s', cfg.batch, a.activity_id, pos),
       encode(sha256(convert_to(format('seed-join:%s:%s', a.activity_id, pos), 'UTF8')), 'hex'),
       201, jsonb_build_object('activity_id', a.activity_id, 'state',
                              CASE WHEN pos = 2 THEN 'confirmed' ELSE 'waitlisted' END),
       a.created_at + interval '1 day' + pos * interval '1 minute'
FROM seed_activities a CROSS JOIN seed_config cfg
CROSS JOIN LATERAL unnest(ARRAY[2, a.confirmed_count + 1]) pos
WHERE a.category_no = 1 AND a.activity_no = 1;

-- Assert the exact quotas before the independent integrity checks.
DO $$
BEGIN
    IF EXISTS (
        SELECT FROM cities c CROSS JOIN seed_config cfg LEFT JOIN (
            SELECT city_id, count(*) AS actual_count FROM seed_users GROUP BY city_id
        ) u ON u.city_id = c.id
        WHERE u.actual_count IS DISTINCT FROM cfg.users_per_city::bigint
    ) THEN RAISE EXCEPTION 'User quota mismatch'; END IF;
    IF EXISTS (
        SELECT FROM seed_quotas q LEFT JOIN (
            SELECT city_id, category_id, count(*) AS actual_count
            FROM seed_activities GROUP BY city_id, category_id
        ) a USING (city_id, category_id)
        WHERE a.actual_count IS DISTINCT FROM q.activity_count::bigint
    ) THEN RAISE EXCEPTION 'Activity quota mismatch'; END IF;
END $$;

\ir validate_test_data.sql

CALL refresh_daily_activity_stats();
COMMIT;

ANALYZE users, profiles, user_interests, activities, activity_interests, registrations,
        chat_messages, audit_log, auth_sessions, registration_attempts,
        password_reset_attempts, idempotency_requests, daily_activity_stats;
