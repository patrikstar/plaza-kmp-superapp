CREATE TABLE auth_user (
    id            uuid PRIMARY KEY,
    -- Trimmed and in lower case, so one address is one account.
    email         text        NOT NULL UNIQUE,
    name          text        NOT NULL,
    password_hash text        NOT NULL,
    created_at    timestamptz NOT NULL
);

-- A code sent by email that waits to be typed in.
CREATE TABLE auth_challenge (
    id              uuid PRIMARY KEY,
    purpose         text        NOT NULL CHECK (purpose IN ('SIGN_IN', 'SIGN_UP')),
    email           text        NOT NULL,
    -- The account to create; empty for a sign-in, and for a sign-up with an email that is taken.
    name            text,
    password_hash   text,
    code_hash       text        NOT NULL,
    issued_at       timestamptz NOT NULL,
    failed_attempts int         NOT NULL
);

CREATE INDEX auth_challenge_issued_at ON auth_challenge (issued_at);

-- One per device that signed in.
CREATE TABLE auth_session (
    id                    uuid PRIMARY KEY,
    user_id               uuid        NOT NULL REFERENCES auth_user (id) ON DELETE CASCADE,
    device_name           text        NOT NULL,
    refresh_hash          text        NOT NULL,
    previous_refresh_hash text,
    refreshed_at          timestamptz NOT NULL,
    revoked_at            timestamptz
);

CREATE INDEX auth_session_user_id ON auth_session (user_id);
CREATE INDEX auth_session_refreshed_at ON auth_session (refreshed_at);

-- How often an email was tried lately, whether or not it has an account.
CREATE TABLE auth_attempts (
    email      text PRIMARY KEY,
    started_at timestamptz NOT NULL,
    count      int         NOT NULL
);
