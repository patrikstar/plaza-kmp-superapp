-- Money can wait between two people until what it pays for is settled (ADR-050).
-- What is bought; null for a payment that nobody holds.
ALTER TABLE transfers_payment ADD COLUMN held_for uuid;
-- Null for a held payment: no bank answers it, whoever sells does.
ALTER TABLE transfers_payment ALTER COLUMN settles_at DROP NOT NULL;

CREATE INDEX transfers_payment_held ON transfers_payment (recipient_value) WHERE status = 'pending' AND held_for IS NOT NULL;
