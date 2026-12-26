-- Paying from a card (ADR-052).
-- No foreign key: a card belongs to accounts, and one that is gone turns the paying off with a message.
ALTER TABLE subscriptions_subscription ADD COLUMN card_id uuid;
-- When the bank looks at it next, epoch milliseconds: a payment day begins, or another try is due.
ALTER TABLE subscriptions_subscription ADD COLUMN charge_at bigint;
ALTER TABLE subscriptions_subscription ADD CONSTRAINT subscriptions_charged_with_a_card
    CHECK ((card_id IS NULL) = (charge_at IS NULL));

CREATE INDEX subscriptions_subscription_charge_at ON subscriptions_subscription (charge_at) WHERE charge_at IS NOT NULL;

-- The key makes a second payment for the same day impossible.
CREATE TABLE subscriptions_charge (
    subscription_id uuid   NOT NULL REFERENCES subscriptions_subscription (id) ON DELETE CASCADE,
    -- ISO 8601.
    due_on          text   NOT NULL,
    status          text   NOT NULL,
    problem         text,
    first_tried_at  bigint NOT NULL,
    PRIMARY KEY (subscription_id, due_on)
);
