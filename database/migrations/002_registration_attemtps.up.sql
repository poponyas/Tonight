BEGIN;

CREATE TABLE registration_attempts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    token_hash TEXT NOT NULL UNIQUE,
    email VARCHAR(254) NOT NULL,
    password_hash TEXT NOT NULL,

    code_hash TEXT NOT NULL,
    code_expires_at TIMESTAMPTZ NOT NULL,
    last_code_sent_at TIMESTAMPTZ,

    failed_code_attempts INTEGER NOT NULL DEFAULT 0
        CHECK (failed_code_attempts >= 0),

    status TEXT NOT NULL DEFAULT 'pending'
        CHECK (status IN ('pending', 'verified', 'completed')),

    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ NOT NULL,

    CHECK (expires_at > created_at),
    CHECK (
        code_expires_at > created_at
        AND code_expires_at <= expires_at
    )
);

COMMIT;