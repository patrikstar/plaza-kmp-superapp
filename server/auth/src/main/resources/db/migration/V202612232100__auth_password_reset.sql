-- A right code from a "forgot password" email: whoever has the token may set a new password, once.
CREATE TABLE auth_password_reset (
    id         uuid PRIMARY KEY,
    user_id    uuid        NOT NULL REFERENCES auth_user (id) ON DELETE CASCADE,
    token_hash text        NOT NULL,
    issued_at  timestamptz NOT NULL
);

CREATE INDEX auth_password_reset_user_id ON auth_password_reset (user_id);
CREATE INDEX auth_password_reset_issued_at ON auth_password_reset (issued_at);

ALTER TABLE auth_challenge
    DROP CONSTRAINT auth_challenge_purpose_check,
    ADD CONSTRAINT auth_challenge_purpose_check CHECK (purpose IN ('SIGN_IN', 'SIGN_UP', 'RESET'));

CREATE INDEX auth_challenge_email ON auth_challenge (email);

-- Resets are counted apart: too many wrong passwords must not close the way to a new one.
ALTER TABLE auth_attempts
    ADD COLUMN kind text NOT NULL DEFAULT 'SIGN_IN' CHECK (kind IN ('SIGN_IN', 'RESET')),
    DROP CONSTRAINT auth_attempts_pkey,
    ADD PRIMARY KEY (email, kind);

ALTER TABLE auth_attempts ALTER COLUMN kind DROP DEFAULT;
