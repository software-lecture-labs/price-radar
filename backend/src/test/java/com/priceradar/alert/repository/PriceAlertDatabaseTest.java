package com.priceradar.alert.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.priceradar.TestDatabase;
import com.priceradar.alert.domain.PriceAlert;
import com.priceradar.alert.service.PriceAlertService;
import com.priceradar.common.exception.BusinessRuleException;
import com.priceradar.common.exception.ResourceNotFoundException;

@Tag("integration")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class PriceAlertDatabaseTest {

	private TestDatabase database;
	private JdbcClient jdbc;
	private PriceAlertRepository alerts;

	private long ayse;
	private long mehmet;
	private long trendyol;

	@BeforeAll
	void migrate() {
		database = TestDatabase.open();
		database.flyway().migrate();
		jdbc = JdbcClient.create(database.dataSource());
		alerts = new PriceAlertRepository(jdbc);
	}

	@AfterAll
	void dropSchema() {
		if (database != null) {
			database.close();
		}
	}

	@BeforeEach
	void freshData() {
		jdbc.sql("""
				TRUNCATE refresh_tokens, users, product_observations, marketplace_products, source_files, stores
				RESTART IDENTITY CASCADE""")
				.update();
		ayse = user("ayse@example.com");
		mehmet = user("mehmet@example.com");
		trendyol = store("trendyol", "Trendyol");
	}

	@Test
	void savingTwiceReplacesTheTargetAndKeepsOneRow() {
		var phone = product("1", "Telefon");

		assertThat(alerts.save(ayse, phone, new BigDecimal("15000.00"))).isTrue();
		assertThat(alerts.save(ayse, phone, new BigDecimal("14000.00"))).isFalse();

		assertThat(alerts.findTarget(ayse, phone)).hasValueSatisfying(
				target -> assertThat(target).isEqualByComparingTo("14000.00"));
		assertThat(alerts.count(ayse)).isEqualTo(1);
	}

	@Test
	void removeDeletesOnlyThatUsersAlert() {
		var phone = product("1", "Telefon");
		alerts.save(ayse, phone, new BigDecimal("100.00"));
		alerts.save(mehmet, phone, new BigDecimal("100.00"));

		assertThat(alerts.remove(ayse, phone)).isTrue();
		assertThat(alerts.remove(ayse, phone)).isFalse();

		assertThat(alerts.findTarget(ayse, phone)).isEmpty();
		assertThat(alerts.findTarget(mehmet, phone)).isPresent();
	}

	@Test
	void listsNewestFirstWithTheCurrentPriceAndWhetherTheTargetIsReached() {
		var phone = product("1", "Telefon");
		var headphones = product("2", "Kulaklık");
		var laptop = product("3", "Dizüstü");
		var older = source(Instant.parse("2026-10-01T09:00:00Z"));
		var latest = source(Instant.parse("2026-10-02T09:00:00Z"));
		observe(older, phone, 0, "80.00");
		observe(latest, phone, 0, "95.00");
		observe(latest, phone, 1, "90.00");
		observe(latest, laptop, 2, "30000.00");

		alerts.save(ayse, phone, new BigDecimal("90.00"));
		alerts.save(ayse, headphones, new BigDecimal("500.00"));
		alerts.save(ayse, laptop, new BigDecimal("25000.00"));
		alerts.save(mehmet, laptop, new BigDecimal("1.00"));
		createdAt(ayse, phone, "2026-11-01T10:00:00Z");
		createdAt(ayse, headphones, "2026-11-02T10:00:00Z");
		createdAt(ayse, laptop, "2026-11-03T10:00:00Z");

		var list = alerts.findAll(ayse);

		assertThat(list).extracting(PriceAlert::productId).containsExactly(laptop, headphones, phone);
		assertThat(list).extracting(PriceAlert::isReached).containsExactly(false, false, true);
		var phoneAlert = list.get(2);
		// The 80.00 offer is cheaper but older: the price comes from the latest observation.
		assertThat(phoneAlert.currentPrice()).isEqualByComparingTo("90.00");
		assertThat(phoneAlert.targetPrice()).isEqualByComparingTo("90.00");
		assertThat(phoneAlert.storeName()).isEqualTo("Trendyol");
		assertThat(list.get(1).currentPrice()).isNull();
		assertThat(list.get(1).createdAt()).isEqualTo(Instant.parse("2026-11-02T10:00:00Z"));
	}

	@Test
	void lockUserAndProductExistsTellWhetherTheRowsExist() {
		var phone = product("1", "Telefon");

		assertThat(alerts.lockUser(ayse)).isTrue();
		assertThat(alerts.lockUser(9_999)).isFalse();
		assertThat(alerts.productExists(phone)).isTrue();
		assertThat(alerts.productExists(9_999)).isFalse();
	}

	@Test
	void theSchemaRejectsUnknownRowsAndTargetsThatAreNotPositive() {
		var phone = product("1", "Telefon");

		assertThatThrownBy(() -> alerts.save(9_999, phone, BigDecimal.TEN))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> alerts.save(ayse, 9_999, BigDecimal.TEN))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> alerts.save(ayse, phone, BigDecimal.ZERO))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> alerts.save(ayse, phone, new BigDecimal("-5.00")))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void deletingAUserOrAProductRemovesTheirAlerts() {
		var phone = product("1", "Telefon");
		var headphones = product("2", "Kulaklık");
		alerts.save(ayse, phone, BigDecimal.TEN);
		alerts.save(ayse, headphones, BigDecimal.TEN);
		alerts.save(mehmet, phone, BigDecimal.TEN);

		jdbc.sql("DELETE FROM users WHERE id = :id").param("id", mehmet).update();
		jdbc.sql("DELETE FROM marketplace_products WHERE id = :id").param("id", headphones).update();

		assertThat(alerts.findAll(ayse)).extracting(PriceAlert::productId).containsExactly(phone);
		assertThat(alerts.count(mehmet)).isZero();
	}

	@Test
	void theServiceEnforcesTheLimitAgainstTheDatabase() {
		var service = new PriceAlertService(alerts);
		jdbc.sql("""
				INSERT INTO marketplace_products (store_id, external_id, title)
				SELECT :store, 'bulk-' || n, 'Ürün ' || n FROM generate_series(1, :count) AS n""")
				.param("store", trendyol)
				.param("count", PriceAlertService.MAX_ALERTS)
				.update();
		jdbc.sql("""
				INSERT INTO price_alerts (user_id, marketplace_product_id, target_price)
				SELECT :user, id, 100 FROM marketplace_products WHERE external_id LIKE 'bulk-%'""")
				.param("user", ayse)
				.update();
		var oneMore = product("extra", "Bir tane daha");
		var existing = jdbc.sql("SELECT id FROM marketplace_products WHERE external_id = 'bulk-1'")
				.query(Long.class)
				.single();

		assertThatThrownBy(() -> service.save(ayse, oneMore, BigDecimal.TEN)).isInstanceOf(BusinessRuleException.class);
		assertThat(service.save(ayse, existing, new BigDecimal("80.00"))).isFalse();
		assertThat(service.save(mehmet, oneMore, BigDecimal.TEN)).isTrue();
		assertThatThrownBy(() -> service.save(ayse, 9_999, BigDecimal.TEN))
				.isInstanceOf(ResourceNotFoundException.class);
		assertThatThrownBy(() -> service.save(9_999, oneMore, BigDecimal.TEN))
				.isInstanceOf(ResourceNotFoundException.class);
		assertThat(alerts.count(ayse)).isEqualTo(PriceAlertService.MAX_ALERTS);
		assertThat(alerts.findTarget(ayse, existing)).hasValueSatisfying(
				target -> assertThat(target).isEqualByComparingTo("80.00"));
	}

	private record Source(long id, Instant fetchedAt) {
	}

	private long user(String email) {
		return jdbc.sql("""
				INSERT INTO users (email, full_name, password_hash)
				VALUES (:email, 'Test Kullanıcı', '$2a$12$hash') RETURNING id""")
				.param("email", email)
				.query(Long.class)
				.single();
	}

	private long store(String code, String name) {
		return jdbc.sql("INSERT INTO stores (code, name, base_url) VALUES (:code, :name, :url) RETURNING id")
				.param("code", code)
				.param("name", name)
				.param("url", "https://www." + code + ".com")
				.query(Long.class)
				.single();
	}

	private long product(String externalId, String title) {
		return jdbc.sql("""
				INSERT INTO marketplace_products (store_id, external_id, title)
				VALUES (:store, :externalId, :title) RETURNING id""")
				.param("store", trendyol)
				.param("externalId", externalId)
				.param("title", title)
				.query(Long.class)
				.single();
	}

	private Source source(Instant fetchedAt) {
		var id = jdbc.sql("""
				INSERT INTO source_files (store_id, source_path, sha256, action, fetched_at, result_count, raw_document)
				VALUES (:store, :path, :sha, 'search', :fetchedAt, 0, '{}'::jsonb) RETURNING id""")
				.param("store", trendyol)
				.param("path", "data/" + UUID.randomUUID() + ".json")
				.param("sha", (UUID.randomUUID().toString() + UUID.randomUUID()).replace("-", ""))
				.param("fetchedAt", fetchedAt.atOffset(ZoneOffset.UTC))
				.query(Long.class)
				.single();
		return new Source(id, fetchedAt);
	}

	private void observe(Source source, long product, int rowIndex, String price) {
		jdbc.sql("""
				INSERT INTO product_observations (store_id, marketplace_product_id, source_file_id, row_index,
					observed_at, source_url, price)
				VALUES (:store, :product, :source, :row, :observedAt, 'https://example.com/p', :price)""")
				.param("store", trendyol)
				.param("product", product)
				.param("source", source.id())
				.param("row", rowIndex)
				.param("observedAt", source.fetchedAt().atOffset(ZoneOffset.UTC))
				.param("price", new BigDecimal(price))
				.update();
	}

	private void createdAt(long user, long product, String instant) {
		jdbc.sql("""
				UPDATE price_alerts SET created_at = :at
				WHERE user_id = :user AND marketplace_product_id = :product""")
				.param("at", Instant.parse(instant).atOffset(ZoneOffset.UTC))
				.param("user", user)
				.param("product", product)
				.update();
	}

}
