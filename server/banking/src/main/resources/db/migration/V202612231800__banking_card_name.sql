-- An account has any number of cards: what the owner calls one, and the order they were issued in.
ALTER TABLE banking_card ADD COLUMN name text;
ALTER TABLE banking_card ADD COLUMN issued_at bigint;
-- Until now a card was issued together with its account.
UPDATE banking_card SET issued_at = banking_account.opened_at
FROM banking_account WHERE banking_account.id = banking_card.account_id;
ALTER TABLE banking_card ALTER COLUMN issued_at SET NOT NULL;
