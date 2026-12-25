-- Finds parts of words in any language; PostgreSQL has no Ukrainian dictionary (ADR-050).
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE TABLE marketplace_listing (
    -- Made by the app that published it.
    id            uuid PRIMARY KEY,
    seller_id     uuid   NOT NULL REFERENCES auth_user (id) ON DELETE CASCADE,
    status        text   NOT NULL,
    title         text   NOT NULL,
    description   text   NOT NULL,
    price_minor   bigint NOT NULL CHECK (price_minor > 0),
    currency_code text   NOT NULL,
    category      text   NOT NULL,
    condition     text   NOT NULL,
    city          text   NOT NULL,
    published_at  bigint NOT NULL,
    -- Title and description in small letters, as the server makes them: the database's own depend on its locale.
    search_text   text   NOT NULL
);

CREATE INDEX marketplace_listing_seller_id ON marketplace_listing (seller_id);
CREATE INDEX marketplace_listing_newest ON marketplace_listing (published_at DESC, id DESC) WHERE status = 'active';
CREATE INDEX marketplace_listing_cheapest ON marketplace_listing (currency_code, price_minor, id) WHERE status = 'active';
CREATE INDEX marketplace_listing_search ON marketplace_listing USING gin (search_text gin_trgm_ops);

CREATE TABLE marketplace_photo (
    -- Made by the app.
    id          uuid PRIMARY KEY,
    owner_id    uuid    NOT NULL REFERENCES auth_user (id) ON DELETE CASCADE,
    -- Null until a listing names it; deleted after a day without one.
    listing_id  uuid REFERENCES marketplace_listing (id) ON DELETE CASCADE,
    position    integer NOT NULL,
    uploaded_at bigint  NOT NULL
);

CREATE INDEX marketplace_photo_owner_id ON marketplace_photo (owner_id);
CREATE INDEX marketplace_photo_listing_id ON marketplace_photo (listing_id, position);
CREATE INDEX marketplace_photo_unused ON marketplace_photo (uploaded_at) WHERE listing_id IS NULL;

-- Apart from the photo, so a list of listings never reads the pictures.
CREATE TABLE marketplace_photo_file (
    photo_id uuid  NOT NULL REFERENCES marketplace_photo (id) ON DELETE CASCADE,
    size     text  NOT NULL,
    jpeg     bytea NOT NULL,
    PRIMARY KEY (photo_id, size)
);
