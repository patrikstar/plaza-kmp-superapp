-- Whoever has opened an account. The row is locked for every change to the person's money, so changes happen one by one.
CREATE TABLE banking_customer (
    user_id uuid PRIMARY KEY REFERENCES auth_user (id) ON DELETE CASCADE,
    -- Grows with every change; a changed ledger line gets a new number of its own.
    version bigint NOT NULL
);

CREATE TABLE banking_account (
    -- Made by the app that opened it.
    id            uuid PRIMARY KEY,
    user_id       uuid   NOT NULL REFERENCES banking_customer (user_id) ON DELETE CASCADE,
    name          text   NOT NULL,
    iban          text   NOT NULL UNIQUE,
    currency_code text   NOT NULL,
    opened_at     bigint NOT NULL
);

CREATE INDEX banking_account_user_id ON banking_account (user_id);

CREATE TABLE banking_card (
    id           uuid PRIMARY KEY,
    account_id   uuid    NOT NULL REFERENCES banking_account (id) ON DELETE CASCADE,
    network      text    NOT NULL,
    -- Demo numbers in clear text. A real bank would keep a token from the card network instead.
    number       text    NOT NULL UNIQUE,
    expiry_month integer NOT NULL,
    expiry_year  integer NOT NULL,
    cvv          text    NOT NULL,
    holder       text    NOT NULL,
    is_frozen    boolean NOT NULL
);

CREATE INDEX banking_card_account_id ON banking_card (account_id);

CREATE TABLE banking_transfer (
    -- Made by the app: the idempotency key.
    id              uuid PRIMARY KEY,
    from_account_id uuid   NOT NULL REFERENCES banking_account (id) ON DELETE CASCADE,
    to_account_id   uuid   NOT NULL REFERENCES banking_account (id) ON DELETE CASCADE,
    debit_minor     bigint NOT NULL CHECK (debit_minor > 0),
    credit_minor    bigint NOT NULL CHECK (credit_minor > 0),
    -- Decimal text; null within one currency.
    rate            text,
    occurred_at     bigint NOT NULL
);

CREATE INDEX banking_transfer_from_account_id ON banking_transfer (from_account_id);
CREATE INDEX banking_transfer_to_account_id ON banking_transfer (to_account_id);

CREATE TABLE banking_payment (
    -- Made by the app: the idempotency key.
    id              uuid PRIMARY KEY,
    user_id         uuid   NOT NULL REFERENCES banking_customer (user_id) ON DELETE CASCADE,
    account_id      uuid   NOT NULL REFERENCES banking_account (id) ON DELETE CASCADE,
    recipient_name  text   NOT NULL,
    recipient_kind  text   NOT NULL,
    recipient_value text   NOT NULL,
    amount_minor    bigint NOT NULL CHECK (amount_minor > 0),
    status          text   NOT NULL,
    rejection       text,
    purpose         text,
    reference       text,
    sent_at         bigint NOT NULL,
    -- When the recipient's bank answers.
    settles_at      bigint NOT NULL,
    settled_at      bigint
);

CREATE INDEX banking_payment_user_id ON banking_payment (user_id);
CREATE INDEX banking_payment_account_id ON banking_payment (account_id);
CREATE INDEX banking_payment_pending ON banking_payment (settles_at) WHERE status = 'pending';

-- The ledger. A balance is the sum of its account's lines and is stored nowhere, so it can't disagree with them.
CREATE TABLE banking_transaction (
    id           uuid PRIMARY KEY,
    user_id      uuid   NOT NULL REFERENCES banking_customer (user_id) ON DELETE CASCADE,
    account_id   uuid   NOT NULL REFERENCES banking_account (id) ON DELETE CASCADE,
    amount_minor bigint NOT NULL CHECK (amount_minor <> 0),
    kind         text   NOT NULL,
    title        text   NOT NULL,
    payment_id   uuid REFERENCES banking_payment (id) ON DELETE CASCADE,
    occurred_at  bigint NOT NULL,
    version      bigint NOT NULL,
    UNIQUE (user_id, version)
);

CREATE INDEX banking_transaction_account_id ON banking_transaction (account_id) INCLUDE (amount_minor);
CREATE INDEX banking_transaction_payment_id ON banking_transaction (payment_id);

CREATE TABLE banking_recipient (
    user_id       uuid   NOT NULL REFERENCES banking_customer (user_id) ON DELETE CASCADE,
    account_kind  text   NOT NULL,
    account_value text   NOT NULL,
    name          text   NOT NULL,
    last_used_at  bigint NOT NULL,
    PRIMARY KEY (user_id, account_kind, account_value)
);

-- The one-time code of a payment that isn't sent yet. It fits this account, amount and recipient only.
CREATE TABLE banking_payment_code (
    payment_id      uuid PRIMARY KEY,
    user_id         uuid    NOT NULL REFERENCES banking_customer (user_id) ON DELETE CASCADE,
    account_id      uuid    NOT NULL REFERENCES banking_account (id) ON DELETE CASCADE,
    recipient_value text    NOT NULL,
    amount_minor    bigint  NOT NULL,
    code_hash       text    NOT NULL,
    expires_at      bigint  NOT NULL,
    failed_attempts integer NOT NULL
);

CREATE INDEX banking_payment_code_user_id ON banking_payment_code (user_id);
CREATE INDEX banking_payment_code_account_id ON banking_payment_code (account_id);
