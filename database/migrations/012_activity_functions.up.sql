BEGIN;

CREATE FUNCTION get_activity_available_places(
    p_activity_id BIGINT
) RETURNS BIGINT
LANGUAGE plpgsql STABLE AS $$
DECLARE activity_capacity INTEGER;
        activity_confirmed_count BIGINT;
BEGIN
    SELECT a.capacity, COALESCE(av.confirmed_count, 0)
    INTO activity_capacity, activity_confirmed_count
    FROM activities AS a
    JOIN activity_availability AS av ON av.activity_id = a.id
    WHERE a.id = p_activity_id;
    IF NOT FOUND THEN
        RETURN NULL;
    END IF;
    RETURN activity_capacity - activity_confirmed_count;
END;
$$;


CREATE FUNCTION has_user_schedule_conflict(
    p_user_id UUID,
    p_starts_at TIMESTAMPTZ,
    p_ends_at TIMESTAMPTZ,
    p_exclude_activity_id BIGINT
) RETURNS BOOLEAN
LANGUAGE plpgsql STABLE AS $$
DECLARE has_conflict BOOLEAN;
BEGIN
    SELECT EXISTS (
        SELECT 1
        FROM registrations AS r
        JOIN activities AS a ON r.activity_id = a.id
        WHERE r.user_id = p_user_id
          AND r.state IN ('waitlisted', 'confirmed')
          AND a.cancelled_at IS NULL
          AND p_starts_at <= COALESCE(a.ends_at, a.starts_at + INTERVAL '2 hours')
          AND a.starts_at <= p_ends_at
          AND (p_exclude_activity_id IS NULL OR a.id <> p_exclude_activity_id)
    ) INTO has_conflict;

    RETURN has_conflict;
END;
$$;

COMMIT;
