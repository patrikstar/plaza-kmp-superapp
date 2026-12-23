-- A closed account keeps its number, its cards and its history; null while it is open.
ALTER TABLE banking_account ADD COLUMN closed_at bigint;
