-- The country of residence. Accounts from before the question was asked get Ukraine.
ALTER TABLE auth_user ADD COLUMN country text NOT NULL DEFAULT 'UA';
ALTER TABLE auth_user ALTER COLUMN country DROP DEFAULT;

-- A sign-up that waits for its code lacks the country: it has to be started again.
DELETE FROM auth_challenge WHERE purpose = 'SIGN_UP';

ALTER TABLE auth_challenge ADD COLUMN country text;
