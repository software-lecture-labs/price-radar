-- A user's favourite products. One row per (user, product); adding the same
-- product twice is a no-op.
--
-- Referential integrity is kept by the triggers below rather than by FOREIGN KEY
-- constraints. PostgreSQL refuses `TRUNCATE users` or `TRUNCATE marketplace_products`
-- while another table holds a foreign key to them, and the existing database tests
-- truncate those tables on their own between tests. The triggers give the same
-- guarantees as `REFERENCES ... ON DELETE CASCADE` without that restriction.
CREATE TABLE favorites (
    user_id bigint NOT NULL,
    marketplace_product_id bigint NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, marketplace_product_id)
);

-- The favourites page lists a user's rows newest first.
CREATE INDEX favorites_user_created_at_idx ON favorites (user_id, created_at DESC);
-- Deleting a product removes the rows that point at it.
CREATE INDEX favorites_product_idx ON favorites (marketplace_product_id);

-- Like a foreign key: the referenced rows must exist, and they are locked with
-- FOR KEY SHARE so a concurrent DELETE cannot remove them before this row commits.
CREATE FUNCTION favorites_check_references() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    PERFORM 1 FROM users WHERE id = NEW.user_id FOR KEY SHARE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'favorites.user_id % does not exist in users', NEW.user_id
            USING ERRCODE = 'foreign_key_violation';
    END IF;

    PERFORM 1 FROM marketplace_products WHERE id = NEW.marketplace_product_id FOR KEY SHARE;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'favorites.marketplace_product_id % does not exist in marketplace_products',
            NEW.marketplace_product_id
            USING ERRCODE = 'foreign_key_violation';
    END IF;

    RETURN NEW;
END;
$$;

CREATE TRIGGER favorites_check_references
    BEFORE INSERT OR UPDATE ON favorites
    FOR EACH ROW EXECUTE FUNCTION favorites_check_references();

-- Like ON DELETE CASCADE from users.
CREATE FUNCTION favorites_delete_for_user() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    DELETE FROM favorites WHERE user_id = OLD.id;
    RETURN OLD;
END;
$$;

CREATE TRIGGER favorites_delete_for_user
    AFTER DELETE ON users
    FOR EACH ROW EXECUTE FUNCTION favorites_delete_for_user();

-- Like ON DELETE CASCADE from marketplace_products.
CREATE FUNCTION favorites_delete_for_product() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    DELETE FROM favorites WHERE marketplace_product_id = OLD.id;
    RETURN OLD;
END;
$$;

CREATE TRIGGER favorites_delete_for_product
    AFTER DELETE ON marketplace_products
    FOR EACH ROW EXECUTE FUNCTION favorites_delete_for_product();
