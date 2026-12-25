-- Whether this member sees the other one's email: only somebody who typed it does (ADR-050). In conversations that exist
-- both have seen it already.
ALTER TABLE chat_member ADD COLUMN knows_email boolean NOT NULL DEFAULT true;
ALTER TABLE chat_member ALTER COLUMN knows_email DROP DEFAULT;
