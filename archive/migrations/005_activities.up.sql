BEGIN;

CREATE TABLE IF NOT EXISTS activities (
    id UUID PRIMARY KEY,
    organizer_id UUID NOT NULL REFERENCES users(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    category_id BIGINT NOT NULL REFERENCES categories(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    city_id BIGINT NOT NULL REFERENCES cities(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    title VARCHAR(150) NOT NULL,
    description TEXT CHECK (char_length(description) <= 2000),
    location_text VARCHAR(300) NOT NULL,
    starts_at TIMESTAMPTZ NOT NULL,
    ends_at TIMESTAMPTZ,
    capacity INT NOT NULL CHECK (capacity > 0),
    cancelled_at TIMESTAMPTZ,
    cancellation_reason VARCHAR(100),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT activities_end_after_start CHECK (
        ends_at IS NULL OR ends_at > starts_at
    ),
    CONSTRAINT activities_cancellation_reason_allowed CHECK (
        cancellation_reason IN ('organizer_cancelled', 'account_deleted')
    ),
    CONSTRAINT activities_cancellation_fields_together CHECK (
        (cancelled_at IS NOT NULL AND cancellation_reason IS NOT NULL)
        OR
        (cancelled_at IS NULL AND cancellation_reason IS NULL)
    )
);

CREATE TABLE IF NOT EXISTS activity_interests (
    activity_id UUID NOT NULL REFERENCES activities(id)
        ON DELETE CASCADE ON UPDATE RESTRICT,
    interest_id BIGINT NOT NULL REFERENCES interests(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,

    PRIMARY KEY (activity_id, interest_id)
);

CREATE TABLE IF NOT EXISTS registrations (
    id UUID PRIMARY KEY,
    activity_id UUID NOT NULL REFERENCES activities(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    user_id UUID NOT NULL REFERENCES users(id)
        ON DELETE RESTRICT ON UPDATE RESTRICT,
    state VARCHAR(30) NOT NULL CHECK (
        state IN ('confirmed', 'waitlisted', 'cancelled')
    ),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    waitlisted_at TIMESTAMPTZ,
    confirmed_at TIMESTAMPTZ,
    cancelled_at TIMESTAMPTZ,
    cancellation_reason VARCHAR(30),

    CONSTRAINT registrations_cancellation_reason_allowed CHECK (
        cancellation_reason IN ('user_left', 'activity_cancelled', 'account_deleted')
    ),
    CONSTRAINT registrations_confirmed_has_timestamp CHECK (
        state <> 'confirmed' OR confirmed_at IS NOT NULL
    ),
    CONSTRAINT registrations_waitlisted_has_timestamp CHECK (
        state <> 'waitlisted'
        OR (waitlisted_at IS NOT NULL AND confirmed_at IS NULL)
    ),
    CONSTRAINT registrations_cancellation_matches_state CHECK (
        (state = 'cancelled' AND cancelled_at IS NOT NULL AND cancellation_reason IS NOT NULL)
        OR
        (state IN ('confirmed', 'waitlisted') AND cancelled_at IS NULL AND cancellation_reason IS NULL)
    )
);

CREATE UNIQUE INDEX registrations_one_active_episode
    ON registrations (user_id, activity_id)
    WHERE state IN ('confirmed', 'waitlisted');

COMMIT;
