-- Every id is made by the app that added the row.
CREATE TABLE split_group (
    id            uuid PRIMARY KEY,
    name          text   NOT NULL,
    currency_code text   NOT NULL,
    -- Higher with every change; each changed expense or settlement gets a number of its own.
    version       bigint NOT NULL
);

-- A name in a group; an account may be linked to it. Never deleted: expenses need the name.
CREATE TABLE split_member (
    id         uuid PRIMARY KEY,
    group_id   uuid    NOT NULL REFERENCES split_group (id) ON DELETE CASCADE,
    user_id    uuid REFERENCES auth_user (id) ON DELETE SET NULL,
    -- Of a linked member it is only the last known one: theirs is in the profile.
    name       text    NOT NULL,
    is_removed boolean NOT NULL,
    -- The group's version when they were added: the order of the members.
    position   bigint  NOT NULL,
    -- When the account joined, epoch milliseconds. The one that joined first owns the group.
    joined_at  bigint,
    UNIQUE (group_id, user_id)
);

CREATE INDEX split_member_user_id ON split_member (user_id);

-- A deleted one stays as a mark, so an app that was offline learns of it.
CREATE TABLE split_expense (
    id                   uuid PRIMARY KEY,
    group_id             uuid    NOT NULL REFERENCES split_group (id) ON DELETE CASCADE,
    title                text    NOT NULL,
    amount_minor         bigint  NOT NULL CHECK (amount_minor > 0),
    paid_by              uuid    NOT NULL REFERENCES split_member (id),
    split_kind           text    NOT NULL,
    position             bigint  NOT NULL,
    version              bigint  NOT NULL,
    is_deleted           boolean NOT NULL,
    changed_by           uuid REFERENCES split_member (id),
    changed_at           bigint,
    -- A payment of one person's bank (ADR-054), told to nobody else.
    bank_payment_id      text,
    bank_payment_user_id uuid REFERENCES auth_user (id) ON DELETE SET NULL,
    UNIQUE (group_id, version),
    -- One payment is one expense.
    UNIQUE (bank_payment_user_id, bank_payment_id)
);

CREATE INDEX split_expense_paid_by ON split_expense (paid_by);
CREATE INDEX split_expense_changed_by ON split_expense (changed_by);

CREATE TABLE split_expense_participant (
    expense_id uuid    NOT NULL REFERENCES split_expense (id) ON DELETE CASCADE,
    member_id  uuid    NOT NULL REFERENCES split_member (id),
    position   integer NOT NULL,
    -- Depends on the expense's split_kind; none for an equal split.
    value      bigint,
    PRIMARY KEY (expense_id, member_id)
);

CREATE INDEX split_expense_participant_member_id ON split_expense_participant (member_id);

-- Changes that were made already: one that is sent again must not undo a later one.
CREATE TABLE split_expense_change (
    expense_id uuid NOT NULL REFERENCES split_expense (id) ON DELETE CASCADE,
    change_id  uuid NOT NULL,
    PRIMARY KEY (expense_id, change_id)
);

CREATE TABLE split_settlement (
    id              uuid PRIMARY KEY,
    group_id        uuid    NOT NULL REFERENCES split_group (id) ON DELETE CASCADE,
    from_member_id  uuid    NOT NULL REFERENCES split_member (id),
    to_member_id    uuid    NOT NULL REFERENCES split_member (id),
    amount_minor    bigint  NOT NULL CHECK (amount_minor > 0),
    is_bank_payment boolean NOT NULL,
    position        bigint  NOT NULL,
    version         bigint  NOT NULL,
    is_deleted      boolean NOT NULL,
    UNIQUE (group_id, version),
    CHECK (from_member_id <> to_member_id)
);

CREATE INDEX split_settlement_from_member_id ON split_settlement (from_member_id);
CREATE INDEX split_settlement_to_member_id ON split_settlement (to_member_id);
