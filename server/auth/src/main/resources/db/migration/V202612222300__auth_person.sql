-- What a person says about themselves when they sign up. Empty for accounts from before this.
ALTER TABLE auth_user
    ADD COLUMN first_name text,
    ADD COLUMN last_name  text,
    ADD COLUMN birth_date date,
    ADD COLUMN phone      text;

-- A sign-up that waits for its code lacks the new fields: it has to be started again.
DELETE FROM auth_challenge WHERE purpose = 'SIGN_UP';

ALTER TABLE auth_challenge
    DROP COLUMN name,
    ADD COLUMN first_name text,
    ADD COLUMN last_name  text,
    ADD COLUMN birth_date date,
    ADD COLUMN phone      text;
