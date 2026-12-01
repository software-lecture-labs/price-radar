package com.priceradar.favorite.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.priceradar.favorite.domain.Favorite;

/** Data access for the {@code favorites} table. Business rules live in the service layer. */
@Repository
public class FavoriteRepository {

	// The current price is the cheapest offer at the latest observation time, as in ProductQueries.
	private static final String LIST = """
			SELECT f.marketplace_product_id AS product_id, p.title, p.brand, p.image_url,
				s.code AS store_code, s.name AS store_name,
				cur.price, cur.currency, cur.in_stock, f.created_at
			FROM favorites f
			JOIN marketplace_products p ON p.id = f.marketplace_product_id
			JOIN stores s ON s.id = p.store_id
			LEFT JOIN LATERAL (
				SELECT o.price, o.currency, o.in_stock
				FROM product_observations o
				WHERE o.marketplace_product_id = p.id AND o.store_id = p.store_id
				ORDER BY o.observed_at DESC, o.price, o.id DESC
				LIMIT 1
			) cur ON true
			WHERE f.user_id = :userId
			ORDER BY f.created_at DESC, f.marketplace_product_id DESC
			""";

	private final JdbcClient jdbc;

	public FavoriteRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/**
	 * Locks the user's row until the transaction ends, so two requests from the same user cannot both pass the
	 * favourites limit check. Returns {@code false} if the user does not exist.
	 */
	public boolean lockUser(long userId) {
		return jdbc.sql("SELECT id FROM users WHERE id = :userId FOR NO KEY UPDATE")
				.param("userId", userId)
				.query(Long.class)
				.optional()
				.isPresent();
	}

	public boolean productExists(long productId) {
		return jdbc.sql("SELECT EXISTS (SELECT 1 FROM marketplace_products WHERE id = :productId)")
				.param("productId", productId)
				.query(Boolean.class)
				.single();
	}

	public boolean contains(long userId, long productId) {
		return jdbc.sql("""
				SELECT EXISTS (SELECT 1 FROM favorites
					WHERE user_id = :userId AND marketplace_product_id = :productId)""")
				.param("userId", userId)
				.param("productId", productId)
				.query(Boolean.class)
				.single();
	}

	public int count(long userId) {
		return jdbc.sql("SELECT count(*) FROM favorites WHERE user_id = :userId")
				.param("userId", userId)
				.query(Integer.class)
				.single();
	}

	/** @return {@code true} if a row was inserted, {@code false} if the product was already a favourite */
	public boolean add(long userId, long productId) {
		return jdbc.sql("""
				INSERT INTO favorites (user_id, marketplace_product_id)
				VALUES (:userId, :productId)
				ON CONFLICT (user_id, marketplace_product_id) DO NOTHING""")
				.param("userId", userId)
				.param("productId", productId)
				.update() == 1;
	}

	/** @return {@code true} if a row was deleted */
	public boolean remove(long userId, long productId) {
		return jdbc.sql("DELETE FROM favorites WHERE user_id = :userId AND marketplace_product_id = :productId")
				.param("userId", userId)
				.param("productId", productId)
				.update() == 1;
	}

	/** The user's favourites, most recently added first. */
	public List<Favorite> findAll(long userId) {
		return jdbc.sql(LIST)
				.param("userId", userId)
				.query(FavoriteRepository::favorite)
				.list();
	}

	private static Favorite favorite(ResultSet rs, int row) throws SQLException {
		return new Favorite(
				rs.getLong("product_id"),
				rs.getString("title"),
				rs.getString("brand"),
				rs.getString("image_url"),
				rs.getString("store_code"),
				rs.getString("store_name"),
				rs.getBigDecimal("price"),
				rs.getString("currency"),
				rs.getObject("in_stock", Boolean.class),
				rs.getObject("created_at", OffsetDateTime.class).toInstant());
	}

}
