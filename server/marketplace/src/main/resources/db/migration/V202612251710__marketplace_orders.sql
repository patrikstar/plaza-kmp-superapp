CREATE TABLE marketplace_order (
    -- The payment's id, too: made by the app of the buyer.
    id            uuid PRIMARY KEY,
    listing_id    uuid   NOT NULL REFERENCES marketplace_listing (id) ON DELETE CASCADE,
    seller_id     uuid   NOT NULL REFERENCES auth_user (id) ON DELETE CASCADE,
    buyer_id      uuid   NOT NULL REFERENCES auth_user (id) ON DELETE CASCADE,
    -- As it was bought: after a cancelled order the listing can be changed.
    title         text   NOT NULL,
    price_minor   bigint NOT NULL CHECK (price_minor > 0),
    currency_code text   NOT NULL,
    status        text   NOT NULL,
    created_at    bigint NOT NULL,
    -- When the order ends by itself; null once it is over.
    deadline      bigint,
    -- The buyer, the seller or the deadline; null until then.
    ended_by      text,
    CHECK (seller_id <> buyer_id),
    CHECK ((deadline IS NULL) = (ended_by IS NOT NULL))
);

CREATE INDEX marketplace_order_listing_id ON marketplace_order (listing_id);
CREATE INDEX marketplace_order_seller_id ON marketplace_order (seller_id, created_at DESC);
CREATE INDEX marketplace_order_buyer_id ON marketplace_order (buyer_id, created_at DESC);
CREATE INDEX marketplace_order_due ON marketplace_order (deadline) WHERE deadline IS NOT NULL;
-- Of two buyers one gets it, whatever the code does.
CREATE UNIQUE INDEX marketplace_order_one_buyer ON marketplace_order (listing_id) WHERE status <> 'cancelled';
