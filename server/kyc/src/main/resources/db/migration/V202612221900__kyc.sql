-- One per person: a rejected application is corrected, not started anew.
CREATE TABLE kyc_application (
    user_id             uuid PRIMARY KEY REFERENCES auth_user (id) ON DELETE CASCADE,
    -- Also the id of the first account, so approving twice can't open two.
    id                  uuid   NOT NULL UNIQUE,
    status              text   NOT NULL,
    rejection           text,
    first_name          text,
    last_name           text,
    birth_date          text,
    -- Erased when the application is rejected; only the last digits stay when it is approved.
    tax_number          text,
    document_type       text,
    document_number     text,
    document_expires_on text,
    country             text,
    city                text,
    street              text,
    postal_code         text,
    currency_code       text,
    -- When the review of a sent application ends.
    review_ends_at      bigint
);

CREATE INDEX kyc_application_in_review ON kyc_application (review_ends_at) WHERE status = 'in_review';
