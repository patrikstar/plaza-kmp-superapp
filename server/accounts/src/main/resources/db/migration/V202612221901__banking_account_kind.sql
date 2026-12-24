-- Deposits, loans and credit cards will be accounts of other kinds on the same ledger (ADR-038).
ALTER TABLE banking_account ADD COLUMN kind text NOT NULL DEFAULT 'current';
ALTER TABLE banking_account ALTER COLUMN kind DROP DEFAULT;
