-- Kept only until the answer: approving or rejecting an application deletes its photos.
CREATE TABLE kyc_photo (
    user_id uuid  NOT NULL REFERENCES kyc_application (user_id) ON DELETE CASCADE,
    kind    text  NOT NULL,
    jpeg    bytea NOT NULL,
    PRIMARY KEY (user_id, kind)
);
