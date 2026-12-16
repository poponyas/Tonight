BEGIN;

DROP TRIGGER log_activites_trigger ON activities;
DROP TRIGGER log_registrations_trigger ON registrations;

DROP FUNCTION write_in_audit_log();

COMMIT;
