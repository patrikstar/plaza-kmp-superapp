-- A closed card keeps its number and its place in the history; null while it is open (ADR-046 Amendment 1).
ALTER TABLE accounts_card ADD COLUMN closed_at bigint;
