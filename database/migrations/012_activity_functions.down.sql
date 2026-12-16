BEGIN;

DROP FUNCTION has_user_schedule_conflict(UUID, TIMESTAMPTZ, TIMESTAMPTZ, BIGINT);
DROP FUNCTION get_activity_available_places(BIGINT);

COMMIT;
