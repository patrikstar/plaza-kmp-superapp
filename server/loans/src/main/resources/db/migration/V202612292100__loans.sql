-- What can be asked for now (ADR-055). A loan keeps the rate it started with.
CREATE TABLE loans_terms (
    currency_code     text PRIMARY KEY,
    rate_basis_points integer NOT NULL CHECK (rate_basis_points > 0),
    min_minor         bigint  NOT NULL CHECK (min_minor > 0),
    max_minor         bigint  NOT NULL,
    -- A smaller amount is offered in round numbers.
    offer_step_minor  bigint  NOT NULL CHECK (offer_step_minor > 0),
    CHECK (max_minor >= min_minor)
);

INSERT INTO loans_terms (currency_code, rate_basis_points, min_minor, max_minor, offer_step_minor)
VALUES ('UAH', 2400, 500000, 50000000, 10000),
       ('EUR', 900, 20000, 2000000, 1000),
       ('USD', 1100, 20000, 2000000, 1000);

CREATE TABLE loans_application (
    -- Made by the app; the loan gets it, too.
    id                uuid PRIMARY KEY,
    user_id           uuid    NOT NULL REFERENCES auth_user (id) ON DELETE CASCADE,
    currency_code     text    NOT NULL,
    amount_minor      bigint  NOT NULL CHECK (amount_minor > 0),
    months            integer NOT NULL,
    rate_basis_points integer NOT NULL,
    status            text    NOT NULL,
    sent_at           bigint  NOT NULL,
    -- Erased with the answer.
    income_minor      bigint,
    employment        text,
    -- When the answer is due, epoch milliseconds.
    decide_at         bigint,
    rejection         text,
    offer_minor       bigint,
    offer_ends_at     bigint,
    CHECK ((status = 'pending') = (income_minor IS NOT NULL AND employment IS NOT NULL AND decide_at IS NOT NULL))
);

CREATE INDEX loans_application_user_id ON loans_application (user_id);
CREATE INDEX loans_application_decide_at ON loans_application (decide_at) WHERE decide_at IS NOT NULL;

CREATE TABLE loans_loan (
    id                uuid PRIMARY KEY REFERENCES loans_application (id) ON DELETE CASCADE,
    user_id           uuid    NOT NULL REFERENCES auth_user (id) ON DELETE CASCADE,
    -- On the ledger, where the balance is minus what is owed. No foreign key: accounts belong to another module.
    account_id        uuid    NOT NULL UNIQUE,
    currency_code     text    NOT NULL,
    amount_minor      bigint  NOT NULL CHECK (amount_minor > 0),
    months            integer NOT NULL,
    rate_basis_points integer NOT NULL,
    -- ISO 8601. The schedule is counted from it, not stored.
    started_on        text    NOT NULL,
    -- How many months have their interest on the ledger.
    months_charged    integer NOT NULL DEFAULT 0,
    -- When the bank looks at it next, epoch milliseconds: a payment day begins, or another try is due.
    check_at          bigint,
    repaid_on         text,
    CHECK ((repaid_on IS NULL) = (check_at IS NOT NULL))
);

-- One in each currency, whatever two servers do at once.
CREATE UNIQUE INDEX loans_loan_open ON loans_loan (user_id, currency_code) WHERE repaid_on IS NULL;
CREATE INDEX loans_loan_check_at ON loans_loan (check_at) WHERE check_at IS NOT NULL;

-- The key makes a second payment for the same month impossible.
CREATE TABLE loans_payment (
    loan_id uuid    NOT NULL REFERENCES loans_loan (id) ON DELETE CASCADE,
    number  integer NOT NULL,
    paid_on text    NOT NULL,
    PRIMARY KEY (loan_id, number)
);
