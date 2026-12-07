BEGIN;

CREATE TABLE activities (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    organizer_id UUID NOT NULL REFERENCES users(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    category_id BIGINT NOT NULL REFERENCES categories(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    city_id BIGINT NOT NULL REFERENCES cities(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    title VARCHAR(150) NOT NULL,
    description VARCHAR(2000),
    location_text VARCHAR(300) NOT NULL,
    starts_at TIMESTAMPTZ NOT NULL,
    ends_at TIMESTAMPTZ,
    capacity INTEGER NOT NULL,
    cancelled_at TIMESTAMPTZ,
    cancellation_reason TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT activities_title_not_blank CHECK (btrim(title) <> ''),
    CONSTRAINT activities_location_not_blank CHECK (btrim(location_text) <> ''),
    CONSTRAINT activities_capacity_positive CHECK (capacity > 0),
    CONSTRAINT activities_time_order CHECK (
        starts_at > created_at
        AND ends_at > starts_at
    ),
    CONSTRAINT activities_updated_at_order CHECK (updated_at >= created_at),
    CONSTRAINT activities_cancellation_check CHECK (
        (cancelled_at IS NULL AND cancellation_reason IS NULL)
        OR (
            cancelled_at IS NOT NULL
            AND cancelled_at >= created_at
            AND cancellation_reason IS NOT NULL
            AND cancellation_reason IN ('organizer_cancelled', 'account_deleted')
        )
    )
);

CREATE TABLE activity_interests (
    activity_id BIGINT NOT NULL REFERENCES activities(id)
        ON DELETE CASCADE ON UPDATE RESTRICT,
    interest_id BIGINT NOT NULL REFERENCES interests(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,

    PRIMARY KEY (activity_id, interest_id)
);

CREATE TABLE registrations (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    activity_id BIGINT NOT NULL REFERENCES activities(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    user_id UUID NOT NULL REFERENCES users(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    state TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    waitlisted_at TIMESTAMPTZ,
    confirmed_at TIMESTAMPTZ,
    cancelled_at TIMESTAMPTZ,
    cancellation_reason TEXT,

    CONSTRAINT registrations_state_check CHECK (
        (state = 'waitlisted' AND waitlisted_at IS NOT NULL AND confirmed_at IS NULL AND cancelled_at IS NULL)
        OR (state = 'confirmed' AND confirmed_at IS NOT NULL AND cancelled_at IS NULL)
        OR (state = 'cancelled' AND cancelled_at IS NOT NULL AND (waitlisted_at IS NOT NULL OR confirmed_at IS NOT NULL))
    ),
    CONSTRAINT registrations_cancellation_check CHECK (
        (cancelled_at IS NULL AND cancellation_reason IS NULL)
        OR (
            cancelled_at IS NOT NULL
            AND cancellation_reason IS NOT NULL
            AND cancellation_reason IN ('user_left', 'activity_cancelled', 'account_deleted')
        )
    ),
    CONSTRAINT registrations_time_order CHECK (
        waitlisted_at >= created_at
        AND confirmed_at >= created_at
        AND cancelled_at >= created_at
        AND confirmed_at >= waitlisted_at
        AND cancelled_at >= waitlisted_at
        AND cancelled_at >= confirmed_at
    )
);

CREATE UNIQUE INDEX registrations_active_episode_unique
    ON registrations (activity_id, user_id)
    WHERE state IN ('confirmed', 'waitlisted');

CREATE TABLE idempotency_requests (
    user_id UUID NOT NULL REFERENCES users(id)
        ON DELETE CASCADE ON UPDATE RESTRICT,
    operation TEXT NOT NULL,
    request_key VARCHAR(128) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    response_status SMALLINT NOT NULL,
    response_data JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),

    PRIMARY KEY (user_id, operation, request_key),
    CONSTRAINT idempotency_requests_operation_check CHECK (
        operation IN ('create_activity', 'join_activity', 'join_waitlist')
    ),
    CONSTRAINT idempotency_requests_key_not_blank CHECK (btrim(request_key) <> ''),
    CONSTRAINT idempotency_requests_hash_check CHECK (request_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT idempotency_requests_status_check CHECK (response_status BETWEEN 200 AND 299),
    CONSTRAINT idempotency_requests_data_object CHECK (jsonb_typeof(response_data) = 'object')
);

CREATE TABLE audit_log (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    entity_type TEXT NOT NULL,
    entity_id BIGINT NOT NULL,
    operation TEXT NOT NULL,
    actor_id UUID REFERENCES users(id)
        ON DELETE SET NULL ON UPDATE RESTRICT,
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    old_data JSONB,
    new_data JSONB,

    CONSTRAINT audit_log_entity_type_check CHECK (entity_type IN ('activities', 'registrations')),
    CONSTRAINT audit_log_old_data_object CHECK (jsonb_typeof(old_data) = 'object'),
    CONSTRAINT audit_log_new_data_object CHECK (jsonb_typeof(new_data) = 'object'),
    CONSTRAINT audit_log_operation_check CHECK (
        (operation = 'INSERT' AND old_data IS NULL AND new_data IS NOT NULL)
        OR (operation = 'UPDATE' AND old_data IS NOT NULL AND new_data IS NOT NULL)
        OR (operation = 'DELETE' AND old_data IS NOT NULL AND new_data IS NULL)
    )
);

COMMIT;
