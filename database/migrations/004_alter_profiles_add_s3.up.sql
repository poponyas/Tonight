BEGIN;

ALTER TABLE profiles
    ADD COLUMN avatar_object_key TEXT;

COMMIT;