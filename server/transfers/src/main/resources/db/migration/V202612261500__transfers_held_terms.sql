-- How a purchase changes hands, such as the locker it goes to (ADR-051); only the seller's side reads it.
ALTER TABLE transfers_payment ADD COLUMN held_terms text;
