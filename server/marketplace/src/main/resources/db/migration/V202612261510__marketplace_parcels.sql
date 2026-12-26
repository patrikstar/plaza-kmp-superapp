-- Sent by the delivery service as the parcel with the order's id (ADR-051); otherwise the two people meet.
ALTER TABLE marketplace_order ADD COLUMN by_parcel boolean NOT NULL DEFAULT false;
