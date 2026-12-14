BEGIN;

CREATE VIEW activity_waitlist AS
    SELECT activity_id, COUNT(*) AS waitlisted_count
    FROM registrations
    WHERE state = 'waitlisted'
    GROUP BY activity_id;

CREATE MATERIALIZED VIEW daily_activity_stats AS
    WITH activity_statistics AS (
        SELECT CAST(a.starts_at AT TIME ZONE 'UTC' AS DATE) AS activity_date,
               a.city_id, a.category_id, a.capacity,
               COALESCE(av.confirmed_count, 0) AS confirmed_count,
               COALESCE(aw.waitlisted_count, 0) AS waitlisted_count
        FROM activities AS a
        LEFT JOIN activity_availability AS av ON av.activity_id = a.id
        LEFT JOIN activity_waitlist AS aw ON aw.activity_id = a.id
        WHERE a.cancelled_at IS NULL
    )
    SELECT activity_date, city_id, category_id,
           COUNT(*) AS activities_count,
           SUM(capacity) AS total_capacity,
           SUM(confirmed_count) AS confirmed_count,
           SUM(waitlisted_count) AS waitlisted_count
    FROM activity_statistics
    GROUP BY activity_date, city_id, category_id
    WITH DATA;

COMMIT;
