-- Between two accounts. The pair is stored in one order, so it has one conversation, whoever starts it.
CREATE TABLE chat_conversation (
    id             uuid PRIMARY KEY,
    first_user_id  uuid   NOT NULL REFERENCES auth_user (id) ON DELETE CASCADE,
    second_user_id uuid   NOT NULL REFERENCES auth_user (id) ON DELETE CASCADE,
    -- Grows by one with every change to the conversation; a changed message gets the new number.
    version        bigint NOT NULL,
    UNIQUE (first_user_id, second_user_id),
    CHECK (first_user_id < second_user_id)
);

CREATE INDEX chat_conversation_second_user_id ON chat_conversation (second_user_id);

CREATE TABLE chat_member (
    conversation_id uuid    NOT NULL REFERENCES chat_conversation (id) ON DELETE CASCADE,
    user_id         uuid    NOT NULL REFERENCES auth_user (id) ON DELETE CASCADE,
    -- False for someone who was added by email and hasn't been written to: they aren't told.
    is_listed       boolean NOT NULL,
    -- The sent_at of the newest message they have seen.
    read_up_to      bigint  NOT NULL,
    PRIMARY KEY (conversation_id, user_id)
);

CREATE INDEX chat_member_user_id ON chat_member (user_id);

CREATE TABLE chat_message (
    -- Made by the app that sent it.
    id              uuid PRIMARY KEY,
    conversation_id uuid    NOT NULL REFERENCES chat_conversation (id) ON DELETE CASCADE,
    sender_id       uuid    NOT NULL REFERENCES auth_user (id) ON DELETE CASCADE,
    text            text    NOT NULL,
    -- Epoch milliseconds, different for every message of a conversation: the order of the messages.
    sent_at         bigint  NOT NULL,
    version         bigint  NOT NULL,
    reply_to_id     uuid,
    is_edited       boolean NOT NULL,
    is_deleted      boolean NOT NULL,
    UNIQUE (conversation_id, sent_at),
    UNIQUE (conversation_id, version)
);

CREATE INDEX chat_message_sender_id ON chat_message (sender_id);

CREATE TABLE chat_reaction (
    message_id uuid NOT NULL REFERENCES chat_message (id) ON DELETE CASCADE,
    user_id    uuid NOT NULL REFERENCES auth_user (id) ON DELETE CASCADE,
    emoji      text NOT NULL,
    PRIMARY KEY (message_id, user_id)
);

CREATE INDEX chat_reaction_user_id ON chat_reaction (user_id);
