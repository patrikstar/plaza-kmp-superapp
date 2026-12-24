-- Accounts and cards are a module of their own, and so are transfers (ADR-047).
ALTER TABLE banking_customer RENAME TO accounts_customer;
ALTER TABLE banking_account RENAME TO accounts_account;
ALTER TABLE banking_card RENAME TO accounts_card;
ALTER TABLE banking_transaction RENAME TO accounts_transaction;

ALTER INDEX banking_account_user_id RENAME TO accounts_account_user_id;
ALTER INDEX banking_card_account_id RENAME TO accounts_card_account_id;
ALTER INDEX banking_transaction_account_id RENAME TO accounts_transaction_account_id;
ALTER INDEX banking_transaction_payment_id RENAME TO accounts_transaction_payment_id;

-- A line knows what it needs to show about its payment; the payment itself belongs to transfers.
ALTER TABLE accounts_transaction ADD COLUMN status text;
ALTER TABLE accounts_transaction ADD COLUMN purpose text;
UPDATE accounts_transaction SET status = banking_payment.status, purpose = banking_payment.purpose
FROM banking_payment WHERE banking_payment.id = accounts_transaction.payment_id;
ALTER TABLE accounts_transaction DROP CONSTRAINT banking_transaction_payment_id_fkey;
