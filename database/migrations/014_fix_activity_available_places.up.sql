BEGIN;

CREATE OR REPLACE FUNCTION get_activity_available_places(
    p_activity_id BIGINT
) RETURNS BIGINT
LANGUAGE plpgsql STABLE AS $$
DECLARE activity_capacity INTEGER;
        activity_confirmed_count BIGINT;
BEGIN
    SELECT a.capacity, COALESCE(av.confirmed_count, 0)
    INTO activity_capacity, activity_confirmed_count
    FROM activities AS a
    LEFT JOIN activity_availability AS av ON av.activity_id = a.id
    WHERE a.id = p_activity_id;
    IF NOT FOUND THEN
        RETURN NULL;
    END IF;
    RETURN activity_capacity - activity_confirmed_count;
END;
$$;

COMMIT;
