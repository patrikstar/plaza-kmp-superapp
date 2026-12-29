-- What a savings account opened now earns a year, in hundredths of a percent (ADR-055). An open one keeps its own.
CREATE TABLE accounts_savings_rate (
    currency_code     text PRIMARY KEY,
    rate_basis_points integer NOT NULL CHECK (rate_basis_points > 0)
);

INSERT INTO accounts_savings_rate (currency_code, rate_basis_points)
VALUES ('UAH', 1000), ('EUR', 200), ('USD', 300);

ALTER TABLE accounts_account
    ADD COLUMN rate_basis_points integer,
    -- When the interest of the first unpaid month is paid: the beginning of the month after it. Set forward together with the
    -- payment, so no month is paid twice.
    ADD COLUMN interest_due_at   bigint,
    ADD CONSTRAINT accounts_account_savings
        CHECK ((kind = 'savings') = (rate_basis_points IS NOT NULL AND interest_due_at IS NOT NULL));

CREATE INDEX accounts_account_interest_due_at ON accounts_account (interest_due_at)
    WHERE interest_due_at IS NOT NULL AND closed_at IS NULL;
