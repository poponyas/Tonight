\set ON_ERROR_STOP on
\ir 001_auth_reference_data.sql

BEGIN;

SELECT pg_advisory_xact_lock(hashtextextended('tonight:test-data-seed', 0));

DO $$
DECLARE
    city record;
    category record;
    person_no integer;
    meeting_no integer;
    category_no integer;
    category_count integer;
    future_count integer;
    past_count integer;
    slot_no integer;
    member_no integer;
    message_no integer;
    user_ids uuid[];
    members uuid[];
    tags bigint[];
    user_id_value uuid;
    email_value text;
    activity_id_value bigint;
    password_value text := '$argon2id$v=19$m=19456,t=2,p=1$VG9uaWdodFNlZWQyMDI2IQ$JNroA+hyNExI6oWGUljPIFpqiixu7LPad7SY06zFGdw';
    user_created timestamptz;
    activity_created timestamptz;
    starts timestamptz;
    ends timestamptz;
    cancelled timestamptz;
    joined timestamptz;
    status_value text;
    title_value text;
    capacity_value integer;
    confirmed_count integer;
    waiting_count integer;
    message_count integer;
BEGIN
    IF NOT EXISTS (SELECT FROM cities) OR NOT EXISTS (SELECT FROM categories WHERE is_active)
       OR EXISTS (SELECT FROM categories c WHERE c.is_active AND NOT EXISTS (
           SELECT FROM interests i WHERE i.category_id = c.id AND i.is_active
       )) THEN
        RAISE EXCEPTION 'Необходимо заполнить справочники городов, категорий и интересов';
    END IF;

    IF EXISTS (SELECT FROM users WHERE email LIKE 'demo-seed-%@example.test') THEN
        RAISE EXCEPTION 'Демонстрационные данные уже загружены';
    END IF;

    SELECT count(*) INTO category_count FROM categories WHERE is_active;

    FOR city IN
        SELECT id FROM cities ORDER BY random()
        LIMIT (SELECT ceil(count(*) / 3.0)::integer FROM cities)
    LOOP
        user_ids := ARRAY[]::uuid[];

        FOR person_no IN 1..(12 + floor(random() * 7)::integer) LOOP
            user_id_value := gen_random_uuid();
            user_ids := array_append(user_ids, user_id_value);
            email_value := format('demo-seed-%s-%s@example.test', city.id, person_no);
            user_created := now() - (90 + floor(random() * 90)) * interval '1 day';

            INSERT INTO users (id, email, password_hash, created_at)
            VALUES (user_id_value, email_value, password_value, user_created);

            INSERT INTO profiles (user_id, display_name, city_id, bio, updated_at)
            VALUES (user_id_value,
                    (ARRAY['Александр','Мария','Иван','Анна','Дмитрий','Елена','Артём','Софья',
                           'Максим','Полина','Михаил','Дарья','Никита','Алина','Роман','Виктория'])[1 + floor(random() * 16)::integer],
                    city.id,
                    (ARRAY['Люблю активный отдых.', 'Ищу компанию для встреч.', 'Люблю пробовать новое.',
                           'Буду рад новым знакомствам.', 'Интересуюсь городскими мероприятиями.', NULL])[1 + floor(random() * 6)::integer],
                    user_created);

            INSERT INTO user_interests (user_id, interest_id, created_at)
            SELECT user_id_value, i.id, user_created
            FROM interests i JOIN categories c ON c.id = i.category_id
            WHERE i.is_active AND c.is_active
            ORDER BY random() LIMIT (1 + floor(random() * 5)::integer);

            IF person_no = 1 OR random() < 0.25 THEN
                INSERT INTO auth_sessions (user_id, token_hash, created_at, expires_at, revoked_at)
                VALUES (user_id_value, encode(sha256(convert_to(email_value || ':session', 'UTF8')), 'hex'),
                        now() - interval '15 days', now() - interval '8 days',
                        CASE WHEN random() < 0.5 THEN now() - interval '10 days' END);

                INSERT INTO password_reset_attempts (user_id, code_hash, failed_code_attempts,
                                                     created_at, expires_at, last_code_sent_at, used_at)
                VALUES (user_id_value, encode(sha256(convert_to(email_value || ':reset', 'UTF8')), 'hex'),
                        floor(random() * 3)::integer, now() - interval '2 hours', now() - interval '1 hour',
                        now() - interval '2 hours', CASE WHEN random() < 0.5 THEN now() - interval '90 minutes' END);

                status_value := (ARRAY['pending','verified','completed'])[1 + floor(random() * 3)::integer];

                INSERT INTO registration_attempts (token_hash, email, password_hash, code_hash, status,
                                                   created_at, expires_at, code_expires_at, last_code_sent_at, failed_code_attempts)
                VALUES (encode(sha256(convert_to(email_value || ':registration', 'UTF8')), 'hex'),
                        CASE WHEN status_value = 'completed' THEN email_value ELSE replace(email_value, '@', '-pending@') END,
                        password_value, encode(sha256(convert_to(email_value || ':otp', 'UTF8')), 'hex'), status_value,
                        user_created - interval '10 minutes', user_created + interval '20 minutes',
                        user_created + interval '5 minutes', user_created - interval '10 minutes', floor(random() * 3)::integer);
            END IF;
        END LOOP;

        category_no := 0;

        FOR category IN SELECT id, name FROM categories WHERE is_active ORDER BY random() LOOP
            category_no := category_no + 1;
            future_count := GREATEST(8, ceil(80.0 / category_count)::integer) + floor(random() * 5)::integer;
            past_count := 2 + floor(random() * 4)::integer;

            FOR meeting_no IN 1..(future_count + past_count) LOOP
                slot_no := ((CASE WHEN meeting_no <= future_count THEN meeting_no
                                 ELSE meeting_no - future_count END) - 1) * category_count + category_no - 1;
                SELECT array_agg(u ORDER BY random()) INTO members FROM unnest(user_ids) AS u;

                SELECT array_agg(i.id ORDER BY draw), (array_agg(i.name ORDER BY draw))[1]
                INTO tags, title_value
                FROM (
                    SELECT id, name, random() AS draw FROM interests
                    WHERE category_id = category.id AND is_active
                    ORDER BY draw LIMIT (1 + floor(random() * 3)::integer)
                ) i;

                starts := CASE
                    WHEN meeting_no <= future_count THEN now() + interval '3 hours' + slot_no * interval '6 hours' + random() * interval '1 hour'
                    WHEN category_no = 1 AND meeting_no = future_count + 1 AND random() < 0.4 THEN now() - interval '30 minutes'
                    ELSE now() - interval '6 hours' - slot_no * interval '6 hours' - random() * interval '1 hour'
                END;
                ends := starts + (1 + floor(random() * 4) * 0.5) * interval '1 hour';
                activity_created := LEAST(starts, now()) - interval '14 days';
                cancelled := CASE WHEN meeting_no > 1 AND ends < now() AND random() < 0.15
                                  THEN activity_created + interval '7 days' END;
                capacity_value := 2 + floor(random() * 9)::integer;
                confirmed_count := CASE WHEN random() < 0.4 THEN capacity_value
                                        ELSE 1 + floor(random() * capacity_value)::integer END;
                waiting_count := CASE WHEN cancelled IS NULL AND starts > now() AND confirmed_count = capacity_value
                                      THEN floor(random() * 3)::integer ELSE 0 END;
                message_count := 1 + floor(random() * 10)::integer;

                INSERT INTO activities (organizer_id, category_id, city_id, title, description, location_text,
                                        starts_at, ends_at, capacity, created_at, updated_at, cancelled_at, cancellation_reason)
                VALUES (members[1], category.id, city.id,
                        title_value || (ARRAY[' — собираем компанию', ' с новыми знакомыми', ' в хорошей компании', ' — встреча для всех'])[1 + floor(random() * 4)::integer],
                        (ARRAY['Приглашаем всех желающих.', 'Подробности обсудим в чате.', 'Будем рады новым участникам.'])[1 + floor(random() * 3)::integer],
                        CASE category.name WHEN 'Спорт' THEN 'Спортивная площадка'
                                           WHEN 'Музыка' THEN 'Концертная площадка'
                                           WHEN 'Гастрономия' THEN 'Кафе в центре города'
                                           WHEN 'Киберспорт' THEN 'Компьютерный клуб'
                                           ELSE 'В центре города' END,
                        starts, ends, capacity_value, activity_created, COALESCE(cancelled, activity_created), cancelled,
                        CASE WHEN cancelled IS NOT NULL THEN 'organizer_cancelled' END)
                RETURNING id INTO activity_id_value;

                INSERT INTO activity_interests (activity_id, interest_id)
                SELECT activity_id_value, unnest(tags);

                IF confirmed_count > 1 AND random() < 0.25 THEN
                    INSERT INTO registrations (activity_id, user_id, state, created_at, confirmed_at, cancelled_at, cancellation_reason)
                    VALUES (activity_id_value, members[2], 'cancelled', activity_created + interval '1 hour',
                            activity_created + interval '1 hour', activity_created + interval '2 hours', 'user_left');
                END IF;

                FOR member_no IN 1..(confirmed_count + waiting_count) LOOP
                    joined := CASE WHEN member_no = 1 THEN activity_created
                                   ELSE activity_created + interval '1 day' + member_no * interval '1 minute' END;
                    status_value := CASE WHEN cancelled IS NOT NULL THEN 'cancelled'
                                         WHEN member_no <= confirmed_count THEN 'confirmed' ELSE 'waitlisted' END;

                    INSERT INTO registrations (activity_id, user_id, state, created_at, confirmed_at, waitlisted_at,
                                               cancelled_at, cancellation_reason)
                    VALUES (activity_id_value, members[member_no], status_value, joined,
                            CASE WHEN member_no <= confirmed_count THEN joined END,
                            CASE WHEN member_no > confirmed_count THEN joined END,
                            cancelled, CASE WHEN cancelled IS NOT NULL THEN 'activity_cancelled' END);

                    IF member_no = 1 OR random() < 0.2 THEN
                        INSERT INTO idempotency_requests (user_id, operation, request_key, request_hash,
                                                          response_status, response_data, created_at)
                        VALUES (members[member_no], CASE WHEN member_no = 1 THEN 'create_activity'
                                                       WHEN member_no <= confirmed_count THEN 'join_activity' ELSE 'join_waitlist' END,
                                format('seed-%s-%s', activity_id_value, member_no),
                                encode(sha256(convert_to(format('seed:%s:%s', activity_id_value, member_no), 'UTF8')), 'hex'),
                                201, jsonb_build_object('activity_id', activity_id_value), joined);
                    END IF;
                END LOOP;

                IF cancelled IS NULL THEN
                    INSERT INTO chat_messages (room_id, user_id, text, created_at)
                    SELECT activity_id_value, members[1 + floor(random() * confirmed_count)::integer],
                           (ARRAY['Всем привет!', 'Во сколько лучше подойти?', 'Я буду!', 'До встречи!',
                                  'Кто ещё собирается?', 'Спасибо за организацию!', 'Давайте уточним место.',
                                  'Хорошо, договорились.', 'Я приду немного заранее.'])[1 + floor(random() * 9)::integer],
                           activity_created + interval '2 days' + random() * (LEAST(ends, now()) - activity_created - interval '2 days')
                    FROM generate_series(1, message_count) ORDER BY 4;
                END IF;
            END LOOP;
        END LOOP;
    END LOOP;
END $$;

CALL refresh_daily_activity_stats();

COMMIT;

ANALYZE;
