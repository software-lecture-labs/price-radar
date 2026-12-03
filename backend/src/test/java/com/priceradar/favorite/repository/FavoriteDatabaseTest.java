package com.priceradar.favorite.repository;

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
import com.priceradar.common.exception.BusinessRuleException;
import com.priceradar.common.exception.ResourceNotFoundException;
import com.priceradar.favorite.domain.Favorite;
import com.priceradar.favorite.service.FavoriteService;

@Tag("integration")
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FavoriteDatabaseTest {

	private TestDatabase database;
	private JdbcClient jdbc;
	private FavoriteRepository favorites;

	private long ayse;
	private long mehmet;
	private long trendyol;

	@BeforeAll
	void migrate() {
		database = TestDatabase.open();
		database.flyway().migrate();
		jdbc = JdbcClient.create(database.dataSource());
		favorites = new FavoriteRepository(jdbc);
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
				TRUNCATE favorites, refresh_tokens, users, product_observations, marketplace_products,
					source_files, stores RESTART IDENTITY CASCADE""")
				.update();
		ayse = user("ayse@example.com");
		mehmet = user("mehmet@example.com");
		trendyol = store("trendyol", "Trendyol");
	}

	@Test
	void addingTheSameProductTwiceKeepsOneRow() {
		var phone = product("1", "Telefon");

		assertThat(favorites.add(ayse, phone)).isTrue();
		assertThat(favorites.add(ayse, phone)).isFalse();

		assertThat(favorites.contains(ayse, phone)).isTrue();
		assertThat(favorites.count(ayse)).isEqualTo(1);
	}

	@Test
	void removeDeletesOnlyThatUsersRow() {
		var phone = product("1", "Telefon");
		favorites.add(ayse, phone);
		favorites.add(mehmet, phone);

		assertThat(favorites.remove(ayse, phone)).isTrue();
		assertThat(favorites.remove(ayse, phone)).isFalse();

		assertThat(favorites.contains(ayse, phone)).isFalse();
		assertThat(favorites.contains(mehmet, phone)).isTrue();
	}

	@Test
	void listsNewestFirstWithTheCurrentCheapestPrice() {
		var phone = product("1", "Telefon");
		var headphones = product("2", "Kulaklık");
		var older = source(Instant.parse("2026-10-01T09:00:00Z"));
		var latest = source(Instant.parse("2026-10-02T09:00:00Z"));
		observe(older, phone, 0, "80.00");
		observe(latest, phone, 0, "95.00");
		observe(latest, phone, 1, "90.00");

		favorites.add(ayse, phone);
		favorites.add(ayse, headphones);
		favorites.add(mehmet, headphones);
		addedAt(ayse, phone, "2026-11-01T10:00:00Z");
		addedAt(ayse, headphones, "2026-11-02T10:00:00Z");

		var list = favorites.findAll(ayse);

		assertThat(list).extracting(Favorite::productId).containsExactly(headphones, phone);
		assertThat(list.get(0).hasPrice()).isFalse();
		assertThat(list.get(0).addedAt()).isEqualTo(Instant.parse("2026-11-02T10:00:00Z"));
		var phoneFavorite = list.get(1);
		// The 80.00 offer is cheaper but older: the price comes from the latest observation.
		assertThat(phoneFavorite.price()).isEqualByComparingTo("90.00");
		assertThat(phoneFavorite.title()).isEqualTo("Telefon");
		assertThat(phoneFavorite.storeCode()).isEqualTo("trendyol");
		assertThat(phoneFavorite.storeName()).isEqualTo("Trendyol");
	}

	@Test
	void aUserWithoutFavoritesGetsAnEmptyList() {
		favorites.add(mehmet, product("1", "Telefon"));

		assertThat(favorites.findAll(ayse)).isEmpty();
		assertThat(favorites.count(ayse)).isZero();
	}

	@Test
	void lockUserAndProductExistsTellWhetherTheRowsExist() {
		var phone = product("1", "Telefon");

		assertThat(favorites.lockUser(ayse)).isTrue();
		assertThat(favorites.lockUser(9_999)).isFalse();
		assertThat(favorites.productExists(phone)).isTrue();
		assertThat(favorites.productExists(9_999)).isFalse();
	}

	@Test
	void theSchemaRejectsUnknownUsersAndProducts() {
		var phone = product("1", "Telefon");

		assertThatThrownBy(() -> favorites.add(9_999, phone))
				.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> favorites.add(ayse, 9_999))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void deletingAUserOrAProductRemovesTheirFavorites() {
		var phone = product("1", "Telefon");
		var headphones = product("2", "Kulaklık");
		favorites.add(ayse, phone);
		favorites.add(ayse, headphones);
		favorites.add(mehmet, phone);

		jdbc.sql("DELETE FROM users WHERE id = :id").param("id", mehmet).update();
		jdbc.sql("DELETE FROM marketplace_products WHERE id = :id").param("id", headphones).update();

		assertThat(favorites.findAll(ayse)).extracting(Favorite::productId).containsExactly(phone);
		assertThat(favorites.count(mehmet)).isZero();
	}

	@Test
	void truncatingUsersOrProductsLeavesNoOrphanFavorites() {
		favorites.add(ayse, product("1", "Telefon"));
		jdbc.sql("TRUNCATE refresh_tokens, users RESTART IDENTITY CASCADE").update();
		assertThat(jdbc.sql("SELECT count(*) FROM favorites").query(Integer.class).single()).isZero();

		var newUser = user("yeni@example.com");
		assertThat(favorites.count(newUser)).isZero();

		favorites.add(newUser, product("2", "Kulaklık"));
		jdbc.sql("""
				TRUNCATE product_observations, marketplace_products, source_files, stores RESTART IDENTITY CASCADE""")
				.update();
		assertThat(favorites.count(newUser)).isZero();
	}

	@Test
	void theServiceEnforcesTheLimitAgainstTheDatabase() {
		var service = new FavoriteService(favorites);
		jdbc.sql("""
				INSERT INTO marketplace_products (store_id, external_id, title)
				SELECT :store, 'bulk-' || n, 'Ürün ' || n FROM generate_series(1, :count) AS n""")
				.param("store", trendyol)
				.param("count", FavoriteService.MAX_FAVORITES)
				.update();
		jdbc.sql("""
				INSERT INTO favorites (user_id, marketplace_product_id)
				SELECT :user, id FROM marketplace_products WHERE external_id LIKE 'bulk-%'""")
				.param("user", ayse)
				.update();
		var oneMore = product("extra", "Bir tane daha");
		var alreadyFavorite = jdbc.sql("SELECT id FROM marketplace_products WHERE external_id = 'bulk-1'")
				.query(Long.class)
				.single();

		assertThatThrownBy(() -> service.add(ayse, oneMore)).isInstanceOf(BusinessRuleException.class);
		assertThat(service.add(ayse, alreadyFavorite)).isFalse();
		assertThat(service.add(mehmet, oneMore)).isTrue();
		assertThatThrownBy(() -> service.add(ayse, 9_999)).isInstanceOf(ResourceNotFoundException.class);
		assertThatThrownBy(() -> service.add(9_999, oneMore)).isInstanceOf(ResourceNotFoundException.class);
		assertThat(favorites.count(ayse)).isEqualTo(FavoriteService.MAX_FAVORITES);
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

	private void addedAt(long user, long product, String instant) {
		jdbc.sql("""
				UPDATE favorites SET created_at = :at
				WHERE user_id = :user AND marketplace_product_id = :product""")
				.param("at", Instant.parse(instant).atOffset(ZoneOffset.UTC))
				.param("user", user)
				.param("product", product)
				.update();
	}

}
