BEGIN;

DO $$
BEGIN
    IF (SELECT count(*) FROM cities WHERE name = 'Москва' AND region_name = 'Москва') <> 1
       OR (SELECT count(*) FROM interests AS i JOIN categories AS c ON c.id = i.category_id
           WHERE c.name = 'Досуг' AND i.name = 'Настольные игры') <> 1 THEN
        RAISE EXCEPTION 'Expected Moscow and the board games interest in the reference data';
    END IF;
END;
$$;

INSERT INTO users (id, email, password_hash)
VALUES
    ('00000000-0000-4000-8000-000000000001', 'organizer@example.test', 'test-hash'),
    ('00000000-0000-4000-8000-000000000002', 'anna@example.test', 'test-hash'),
    ('00000000-0000-4000-8000-000000000003', 'boris@example.test', 'test-hash');

INSERT INTO profiles (user_id, display_name, city_id)
SELECT u.id, names.display_name, c.id
FROM users AS u
JOIN (VALUES
    ('organizer@example.test', 'Организатор'),
    ('anna@example.test', 'Аня'),
    ('boris@example.test', 'Борис')
) AS names(email, display_name) ON names.email = u.email
JOIN cities AS c ON c.name = 'Москва' AND c.region_name = 'Москва';

INSERT INTO user_interests (user_id, interest_id)
SELECT u.id, i.id
FROM users AS u
JOIN categories AS c ON c.name = 'Досуг'
JOIN interests AS i ON i.category_id = c.id AND i.name = 'Настольные игры'
WHERE u.email IN ('organizer@example.test', 'anna@example.test', 'boris@example.test');

INSERT INTO activities (
    organizer_id, category_id, city_id, title, location_text,
    starts_at, ends_at, capacity, created_at, updated_at
)
SELECT u.id, c.id, city.id, 'Вечер настольных игр', 'Москва, игровое пространство',
       now() + interval '7 days', now() + interval '7 days 2 hours', 2,
       now() - interval '1 hour', now() - interval '1 hour'
FROM users AS u
JOIN categories AS c ON c.name = 'Досуг'
JOIN cities AS city ON city.name = 'Москва' AND city.region_name = 'Москва'
WHERE u.email = 'organizer@example.test';

INSERT INTO activity_interests (activity_id, interest_id)
SELECT a.id, i.id
FROM activities AS a
JOIN categories AS c ON c.id = a.category_id
JOIN interests AS i ON i.category_id = c.id AND i.name = 'Настольные игры'
WHERE a.organizer_id = '00000000-0000-4000-8000-000000000001';

INSERT INTO registrations (
    activity_id, user_id, state, created_at, waitlisted_at, confirmed_at,
    cancelled_at, cancellation_reason
)
SELECT a.id, u.id, entries.state, now() + entries.created_offset,
       now() + entries.waitlisted_offset, now() + entries.confirmed_offset,
       now() + entries.cancelled_offset, entries.cancellation_reason
FROM activities AS a
JOIN (VALUES
    ('organizer@example.test', 'confirmed', interval '-59 minutes', NULL::interval, interval '-59 minutes', NULL::interval, NULL::text),
    ('anna@example.test', 'cancelled', interval '-50 minutes', NULL::interval, interval '-50 minutes', interval '-20 minutes', 'user_left'),
    ('boris@example.test', 'confirmed', interval '-40 minutes', interval '-40 minutes', interval '-20 minutes', NULL::interval, NULL::text)
) AS entries(email, state, created_offset, waitlisted_offset, confirmed_offset, cancelled_offset, cancellation_reason) ON TRUE
JOIN users AS u ON u.email = entries.email
WHERE a.organizer_id = '00000000-0000-4000-8000-000000000001';

COMMIT;
