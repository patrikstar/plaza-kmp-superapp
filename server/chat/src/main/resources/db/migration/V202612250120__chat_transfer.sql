-- A message can be a transfer: only its id, what it shows belongs to transfers (ADR-047).
ALTER TABLE chat_message ADD COLUMN transfer_id uuid;
