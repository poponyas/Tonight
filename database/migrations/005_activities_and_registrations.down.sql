BEGIN;

DROP TABLE audit_log;
DROP TABLE idempotency_requests;
DROP TABLE registrations;
DROP TABLE activity_interests;
DROP TABLE activities;

COMMIT;
