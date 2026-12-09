BEGIN;

CREATE VIEW activity_availability AS
    SELECT activity_id, count(*) AS confirmed_count
    FROM registrations
    WHERE state = 'confirmed'
    GROUP BY activity_id;

COMMIT;