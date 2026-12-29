-- Whoever scans a group's QR code may join it (ADR-053), until it expires or is turned off.
CREATE TABLE split_join_code (
    -- Of the secret in the picture, which is stored nowhere.
    code_hash  text PRIMARY KEY,
    group_id   uuid   NOT NULL REFERENCES split_group (id) ON DELETE CASCADE,
    created_by uuid   NOT NULL REFERENCES split_member (id),
    -- Epoch milliseconds.
    expires_at bigint NOT NULL
);

CREATE INDEX split_join_code_group_id ON split_join_code (group_id);
CREATE INDEX split_join_code_created_by ON split_join_code (created_by);
