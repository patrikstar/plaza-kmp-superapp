-- Somebody with an account is asked to become a member who is only a name so far (ADR-053). Gone once it is answered.
CREATE TABLE split_invitation (
    id         uuid PRIMARY KEY,
    group_id   uuid   NOT NULL REFERENCES split_group (id) ON DELETE CASCADE,
    member_id  uuid   NOT NULL UNIQUE REFERENCES split_member (id) ON DELETE CASCADE,
    user_id    uuid   NOT NULL REFERENCES auth_user (id) ON DELETE CASCADE,
    invited_by uuid   NOT NULL REFERENCES split_member (id),
    -- Epoch milliseconds.
    created_at bigint NOT NULL,
    UNIQUE (group_id, user_id)
);

CREATE INDEX split_invitation_user_id ON split_invitation (user_id);
CREATE INDEX split_invitation_invited_by ON split_invitation (invited_by);
