-- What a card paid for (ADR-052): the card, and one of the Budget's preset categories.
ALTER TABLE accounts_transaction ADD COLUMN card_id uuid REFERENCES accounts_card (id) ON DELETE SET NULL;
ALTER TABLE accounts_transaction ADD COLUMN category_key text;
CREATE INDEX accounts_transaction_card_id ON accounts_transaction (card_id);
