BEGIN;

ALTER TABLE profiles
    DROP COLUMN avatar_object_key;

COMMIT;