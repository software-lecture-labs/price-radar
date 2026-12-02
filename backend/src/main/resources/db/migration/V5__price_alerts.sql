-- A user's price alerts: "tell me when this product costs at most target_price".
-- One alert per (user, product); setting a new target replaces the old one.
-- The target is in the product's own price currency. Whether an alert is reached
-- is not stored: it is worked out from the latest price each time it is read, so
-- importing new prices needs no extra step.
CREATE TABLE price_alerts (
    user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    marketplace_product_id bigint NOT NULL REFERENCES marketplace_products(id) ON DELETE CASCADE,
    target_price numeric(16, 2) NOT NULL CHECK (target_price > 0 AND target_price < 'Infinity'::numeric),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, marketplace_product_id)
);

-- The alerts page lists a user's rows newest first.
CREATE INDEX price_alerts_user_created_at_idx ON price_alerts (user_id, created_at DESC);
-- Lets ON DELETE CASCADE find the rows of a deleted product without a full scan.
CREATE INDEX price_alerts_product_idx ON price_alerts (marketplace_product_id);
