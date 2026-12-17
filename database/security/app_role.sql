\set ON_ERROR_STOP on
\set ECHO none
\getenv app_user APP_POSTGRES_USER
\getenv app_password APP_POSTGRES_PASSWORD
\getenv chat_user CHAT_POSTGRES_USER
\getenv chat_password CHAT_POSTGRES_PASSWORD
SELECT current_database() AS database_name \gset

BEGIN;

SELECT format('CREATE ROLE %I', :'app_user')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = :'app_user') \gexec
SELECT format('CREATE ROLE %I', :'chat_user')
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = :'chat_user') \gexec

ALTER ROLE :"app_user" LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS NOINHERIT PASSWORD :'app_password';
ALTER ROLE :"chat_user" LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE NOREPLICATION NOBYPASSRLS NOINHERIT PASSWORD :'chat_password';

REVOKE CREATE ON SCHEMA public FROM PUBLIC;
REVOKE CREATE, TEMPORARY ON DATABASE :"database_name" FROM PUBLIC;
REVOKE ALL PRIVILEGES ON DATABASE :"database_name" FROM :"app_user", :"chat_user";
GRANT CONNECT ON DATABASE :"database_name" TO :"app_user", :"chat_user";
REVOKE ALL PRIVILEGES ON SCHEMA public FROM :"app_user", :"chat_user";
GRANT USAGE ON SCHEMA public TO :"app_user", :"chat_user";

REVOKE ALL PRIVILEGES ON ALL TABLES IN SCHEMA public FROM PUBLIC, :"app_user", :"chat_user";
REVOKE ALL PRIVILEGES ON ALL SEQUENCES IN SCHEMA public FROM PUBLIC, :"app_user", :"chat_user";
REVOKE ALL PRIVILEGES ON ALL ROUTINES IN SCHEMA public FROM PUBLIC, :"app_user", :"chat_user";
ALTER DEFAULT PRIVILEGES IN SCHEMA public REVOKE EXECUTE ON FUNCTIONS FROM PUBLIC;

GRANT SELECT ON public.cities, public.categories, public.interests TO :"app_user";
GRANT UPDATE (id) ON public.cities, public.categories, public.interests TO :"app_user";
GRANT SELECT, INSERT ON public.users TO :"app_user";
GRANT UPDATE (email, password_hash, deleted_at) ON public.users TO :"app_user";
GRANT SELECT, INSERT, UPDATE, DELETE ON public.profiles TO :"app_user";
GRANT SELECT, INSERT, DELETE ON public.user_interests TO :"app_user";
GRANT SELECT, INSERT, UPDATE ON public.auth_sessions, public.password_reset_attempts TO :"app_user";
GRANT SELECT, INSERT, UPDATE, DELETE ON public.registration_attempts TO :"app_user";
GRANT SELECT, INSERT, UPDATE ON public.activities, public.registrations TO :"app_user";
GRANT SELECT, DELETE ON public.idempotency_requests TO :"app_user";
GRANT INSERT ON public.audit_log TO :"app_user";
GRANT USAGE ON SEQUENCE public.activities_id_seq, public.registrations_id_seq, public.audit_log_id_seq TO :"app_user";
GRANT SELECT ON public.activity_interests TO :"app_user";
GRANT INSERT, DELETE ON public.activity_interests TO :"app_user";
GRANT SELECT ON public.activity_availability, public.activity_waitlist, public.daily_activity_stats TO :"app_user";
GRANT MAINTAIN ON public.daily_activity_stats TO :"app_user";
GRANT EXECUTE ON FUNCTION public.get_activity_available_places(BIGINT) TO :"app_user";
GRANT EXECUTE ON FUNCTION public.has_user_schedule_conflict(UUID, TIMESTAMPTZ, TIMESTAMPTZ, BIGINT) TO :"app_user";
GRANT EXECUTE ON PROCEDURE public.refresh_daily_activity_stats() TO :"app_user";

GRANT SELECT, INSERT ON public.chat_messages TO :"chat_user";
GRANT USAGE ON SEQUENCE public.chat_messages_id_seq TO :"chat_user";

COMMIT;
