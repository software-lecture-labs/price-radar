-- A user's favourite products. One row per (user, product); adding the same
-- product twice is a no-op. Deleting a user or a product removes its rows.
CREATE TABLE favorites (
    user_id bigint NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    marketplace_product_id bigint NOT NULL REFERENCES marketplace_products(id) ON DELETE CASCADE,
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, marketplace_product_id)
);

-- The favourites page lists a user's rows newest first.
CREATE INDEX favorites_user_created_at_idx ON favorites (user_id, created_at DESC);
-- Lets ON DELETE CASCADE find the rows of a deleted product without a full scan.
CREATE INDEX favorites_product_idx ON favorites (marketplace_product_id);
