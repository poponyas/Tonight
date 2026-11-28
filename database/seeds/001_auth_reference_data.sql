BEGIN;

SELECT pg_advisory_xact_lock(hashtextextended('tonight:auth-reference-seed', 0));

INSERT INTO cities (name, region_name, time_zone)
SELECT 'Москва', 'Москва', 'Europe/Moscow'
WHERE NOT EXISTS (
    SELECT 1 FROM cities
    WHERE name = 'Москва' AND region_name = 'Москва' AND time_zone = 'Europe/Moscow'
);

INSERT INTO categories (name, is_active)
VALUES ('Досуг', TRUE)
ON CONFLICT (name) DO NOTHING;

INSERT INTO interests (category_id, name, is_active)
SELECT id, 'Настольные игры', TRUE
FROM categories
WHERE name = 'Досуг'
ON CONFLICT (category_id, name) DO NOTHING;

COMMIT;
