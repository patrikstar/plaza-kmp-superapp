-- Everything that moves money is a module of its own (ADR-047).
ALTER TABLE banking_transfer RENAME TO transfers_own;
ALTER TABLE banking_payment RENAME TO transfers_payment;
ALTER TABLE banking_recipient RENAME TO transfers_recipient;
ALTER TABLE banking_payment_code RENAME TO transfers_payment_code;

ALTER INDEX banking_transfer_from_account_id RENAME TO transfers_own_from_account_id;
ALTER INDEX banking_transfer_to_account_id RENAME TO transfers_own_to_account_id;
ALTER INDEX banking_payment_user_id RENAME TO transfers_payment_user_id;
ALTER INDEX banking_payment_account_id RENAME TO transfers_payment_account_id;
ALTER INDEX banking_payment_pending RENAME TO transfers_payment_pending;
ALTER INDEX banking_payment_code_user_id RENAME TO transfers_payment_code_user_id;
ALTER INDEX banking_payment_code_account_id RENAME TO transfers_payment_code_account_id;

-- Whoever has sent, received or asked for money. The row is locked for every change to the person's transfers.
CREATE TABLE transfers_person (
    user_id uuid PRIMARY KEY REFERENCES auth_user (id) ON DELETE CASCADE,
    -- Grows with every change; a changed payment or person transfer gets a new number of its own.
    version bigint NOT NULL
);

ALTER TABLE transfers_payment ADD COLUMN currency_code text;
UPDATE transfers_payment SET currency_code = accounts_account.currency_code
FROM accounts_account WHERE accounts_account.id = transfers_payment.account_id;
ALTER TABLE transfers_payment ALTER COLUMN currency_code SET NOT NULL;

-- The request for money it paid.
ALTER TABLE transfers_payment ADD COLUMN request_id uuid;

ALTER TABLE transfers_payment ADD COLUMN version bigint;
UPDATE transfers_payment SET version = numbered.version
FROM (
    SELECT id, row_number() OVER (PARTITION BY user_id ORDER BY sent_at, id) AS version FROM transfers_payment
) AS numbered
WHERE numbered.id = transfers_payment.id;
ALTER TABLE transfers_payment ALTER COLUMN version SET NOT NULL;
ALTER TABLE transfers_payment ADD CONSTRAINT transfers_payment_user_id_version_key UNIQUE (user_id, version);
DROP INDEX transfers_payment_user_id;

INSERT INTO transfers_person (user_id, version)
SELECT user_id, count(*) FROM transfers_payment GROUP BY user_id;
-- Saved recipients come with every answer, but an app only asks for what is new.
INSERT INTO transfers_person (user_id, version)
SELECT DISTINCT user_id, 0 FROM transfers_recipient ON CONFLICT DO NOTHING;

-- Money between two users, sent or asked for, as both of them see it.
CREATE TABLE transfers_shared (
    -- Made by the app: the payment's id for money that was sent, the request's own otherwise.
    id               uuid PRIMARY KEY,
    kind             text   NOT NULL,
    payer_id         uuid   NOT NULL REFERENCES auth_user (id) ON DELETE CASCADE,
    receiver_id      uuid   NOT NULL REFERENCES auth_user (id) ON DELETE CASCADE,
    amount_minor     bigint NOT NULL CHECK (amount_minor > 0),
    currency_code    text   NOT NULL,
    status           text   NOT NULL,
    created_at       bigint NOT NULL,
    payer_version    bigint NOT NULL,
    receiver_version bigint NOT NULL,
    CHECK (payer_id <> receiver_id)
);

CREATE INDEX transfers_shared_payer_id ON transfers_shared (payer_id, payer_version);
CREATE INDEX transfers_shared_receiver_id ON transfers_shared (receiver_id, receiver_version);

-- New shared transfers that the rest of the server hasn't been told about: written together with the transfer, so
-- neither a crash nor a failed listener loses one.
CREATE TABLE transfers_event (
    transfer_id uuid PRIMARY KEY REFERENCES transfers_shared (id) ON DELETE CASCADE,
    author_id   uuid   NOT NULL,
    other_id    uuid   NOT NULL,
    created_at  bigint NOT NULL
);
