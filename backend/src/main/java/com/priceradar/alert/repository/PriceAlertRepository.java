package com.priceradar.alert.repository;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.priceradar.alert.domain.PriceAlert;

/** Data access for the {@code price_alerts} table. Business rules live in the service layer. */
@Repository
public class PriceAlertRepository {

	// The current price is the cheapest offer at the latest observation time, as in ProductQueries.
	private static final String LIST = """
			SELECT a.marketplace_product_id AS product_id, p.title, p.brand, p.image_url,
				s.code AS store_code, s.name AS store_name, a.target_price,
				cur.price AS current_price, cur.currency, cur.in_stock, a.created_at
			FROM price_alerts a
			JOIN marketplace_products p ON p.id = a.marketplace_product_id
			JOIN stores s ON s.id = p.store_id
			LEFT JOIN LATERAL (
				SELECT o.price, o.currency, o.in_stock
				FROM product_observations o
				WHERE o.marketplace_product_id = p.id AND o.store_id = p.store_id
				ORDER BY o.observed_at DESC, o.price, o.id DESC
				LIMIT 1
			) cur ON true
			WHERE a.user_id = :userId
			ORDER BY a.created_at DESC, a.marketplace_product_id DESC
			""";

	private final JdbcClient jdbc;

	public PriceAlertRepository(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/**
	 * Locks the user's row until the transaction ends, so two requests from the same user cannot both pass the
	 * alert limit check. Returns {@code false} if the user does not exist.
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

	/** The user's target price for a product, if they have an alert for it. */
	public Optional<BigDecimal> findTarget(long userId, long productId) {
		return jdbc.sql("""
				SELECT target_price FROM price_alerts
				WHERE user_id = :userId AND marketplace_product_id = :productId""")
				.param("userId", userId)
				.param("productId", productId)
				.query(BigDecimal.class)
				.optional();
	}

	public int count(long userId) {
		return jdbc.sql("SELECT count(*) FROM price_alerts WHERE user_id = :userId")
				.param("userId", userId)
				.query(Integer.class)
				.single();
	}

	/**
	 * Creates the alert, or replaces the target of an existing one.
	 *
	 * @return {@code true} if a new alert was created, {@code false} if an existing one was updated
	 */
	public boolean save(long userId, long productId, BigDecimal targetPrice) {
		// xmax is 0 only for a row this statement inserted; an updated row carries this transaction's id.
		return jdbc.sql("""
				INSERT INTO price_alerts (user_id, marketplace_product_id, target_price)
				VALUES (:userId, :productId, :targetPrice)
				ON CONFLICT (user_id, marketplace_product_id)
				DO UPDATE SET target_price = EXCLUDED.target_price, updated_at = now()
				RETURNING (xmax = 0) AS inserted""")
				.param("userId", userId)
				.param("productId", productId)
				.param("targetPrice", targetPrice)
				.query(Boolean.class)
				.single();
	}

	/** @return {@code true} if a row was deleted */
	public boolean remove(long userId, long productId) {
		return jdbc.sql("DELETE FROM price_alerts WHERE user_id = :userId AND marketplace_product_id = :productId")
				.param("userId", userId)
				.param("productId", productId)
				.update() == 1;
	}

	/** The user's alerts, most recently created first. */
	public List<PriceAlert> findAll(long userId) {
		return jdbc.sql(LIST)
				.param("userId", userId)
				.query(PriceAlertRepository::priceAlert)
				.list();
	}

	private static PriceAlert priceAlert(ResultSet rs, int row) throws SQLException {
		return new PriceAlert(
				rs.getLong("product_id"),
				rs.getString("title"),
				rs.getString("brand"),
				rs.getString("image_url"),
				rs.getString("store_code"),
				rs.getString("store_name"),
				rs.getBigDecimal("target_price"),
				rs.getBigDecimal("current_price"),
				rs.getString("currency"),
				rs.getObject("in_stock", Boolean.class),
				rs.getObject("created_at", OffsetDateTime.class).toInstant());
	}

}
