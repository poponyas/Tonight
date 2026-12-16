BEGIN;

CREATE TABLE password_reset_attempts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL UNIQUE REFERENCES users(id)
        ON DELETE CASCADE ON UPDATE RESTRICT,
    code_hash TEXT NOT NULL,
    failed_code_attempts INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ NOT NULL,
    last_code_sent_at TIMESTAMPTZ,
    used_at TIMESTAMPTZ,

    CONSTRAINT password_reset_attempts_code_not_blank CHECK (btrim(code_hash) <> ''),
    CONSTRAINT password_reset_attempts_failed_code_attempts_check CHECK (
        failed_code_attempts BETWEEN 0 AND 5
    ),
    CONSTRAINT password_reset_attempts_expiration_check CHECK (expires_at > created_at),
    CONSTRAINT password_reset_attempts_sent_at_check CHECK (
        last_code_sent_at IS NULL OR last_code_sent_at >= created_at
    ),
    CONSTRAINT password_reset_attempts_used_at_check CHECK (
        used_at IS NULL OR used_at >= created_at
    )
);

COMMIT;
