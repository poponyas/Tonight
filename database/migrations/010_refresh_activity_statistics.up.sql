BEGIN;

CREATE PROCEDURE refresh_daily_activity_stats()
LANGUAGE plpgsql
AS $$
BEGIN
    REFRESH MATERIALIZED VIEW daily_activity_stats;
END;
$$;

COMMIT;
