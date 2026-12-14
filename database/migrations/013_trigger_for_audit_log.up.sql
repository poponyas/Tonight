BEGIN;

CREATE FUNCTION write_in_audit_log()
RETURNS TRIGGER
LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'UPDATE' THEN
        IF OLD IS NOT DISTINCT FROM NEW THEN
            RETURN NULL;
        END IF;
    END IF;

    INSERT INTO audit_log(
        entity_type,
        entity_id,
        operation,
        actor_id,
        old_data,
        new_data
    ) VALUES (
        TG_TABLE_NAME,
        CASE WHEN TG_OP = 'DELETE' THEN OLD.id ELSE NEW.id END,
        TG_OP,
        CAST(NULLIF(current_setting('app.actor_id', true), '') AS UUID),
        CASE WHEN TG_OP IN ('UPDATE', 'DELETE') THEN to_jsonb(OLD) ELSE NULL END,
        CASE WHEN TG_OP IN ('INSERT', 'UPDATE') THEN to_jsonb(NEW) ELSE NULL END
    );

    RETURN NULL;
END;
$$;


CREATE TRIGGER log_activites_trigger
AFTER UPDATE OR DELETE OR INSERT ON activities
FOR EACH ROW
EXECUTE FUNCTION write_in_audit_log();

CREATE TRIGGER log_registrations_trigger
AFTER UPDATE OR DELETE OR INSERT ON registrations
FOR EACH ROW
EXECUTE FUNCTION write_in_audit_log();


COMMIT;
