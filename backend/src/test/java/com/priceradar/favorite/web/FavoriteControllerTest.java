package com.priceradar.favorite.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import com.priceradar.common.exception.BusinessRuleException;
import com.priceradar.common.exception.ResourceNotFoundException;
import com.priceradar.favorite.domain.Favorite;
import com.priceradar.favorite.service.FavoriteService;

@WebMvcTest(FavoriteController.class)
@AutoConfigureMockMvc(addFilters = false)
class FavoriteControllerTest {

	// What JwtAuthenticationFilter puts in the security context: the token subject is the user id.
	private static final UsernamePasswordAuthenticationToken USER_42 = new UsernamePasswordAuthenticationToken("42",
			null, List.of());

	private static final Favorite PHONE = new Favorite(7, "Apple iPhone 17 Pro Max 256 GB", "Apple",
			"https://cdn.example.com/p.jpg", "hepsiburada", "Hepsiburada", new BigDecimal("115199.00"), "TRY", true,
			Instant.parse("2026-11-30T12:00:00Z"));

	private static final Favorite UNPRICED = new Favorite(8, "Kablosuz Kulaklık", null, null, "trendyol",
			"Trendyol", null, null, null, Instant.parse("2026-11-29T12:00:00Z"));

	@Autowired
	private MockMvcTester mockMvc;

	@MockitoBean
	private FavoriteService favorites;

	@Test
	void listsTheSignedInUsersFavorites() {
		given(favorites.list(42)).willReturn(List.of(PHONE, UNPRICED));

		var body = assertThat(mockMvc.get().uri("/api/v1/me/favorites").principal(USER_42))
				.hasStatusOk()
				.bodyJson();

		body.extractingPath("$").asArray().hasSize(2);
		body.extractingPath("$[0].productId").asNumber().isEqualTo(7);
		body.extractingPath("$[0].title").asString().isEqualTo("Apple iPhone 17 Pro Max 256 GB");
		body.extractingPath("$[0].store.code").asString().isEqualTo("hepsiburada");
		body.extractingPath("$[0].store.name").asString().isEqualTo("Hepsiburada");
		body.extractingPath("$[0].price").asNumber()
				.satisfies(price -> assertThat(price.doubleValue()).isEqualTo(115199.0));
		body.extractingPath("$[0].addedAt").asString().isEqualTo("2026-11-30T12:00:00Z");
		body.extractingPath("$[1].productId").asNumber().isEqualTo(8);
	}

	@Test
	void aFavoriteWithoutAPriceLeavesThePriceFieldsOut() {
		given(favorites.list(42)).willReturn(List.of(UNPRICED));

		var body = assertThat(mockMvc.get().uri("/api/v1/me/favorites").principal(USER_42))
				.hasStatusOk()
				.bodyJson();

		body.doesNotHavePath("$[0].price");
		body.doesNotHavePath("$[0].inStock");
		body.extractingPath("$[0].title").asString().isEqualTo("Kablosuz Kulaklık");
	}

	@Test
	void reportsWhetherAProductIsAFavorite() {
		given(favorites.isFavorite(42, 7)).willReturn(true);
		given(favorites.isFavorite(42, 8)).willReturn(false);

		assertThat(mockMvc.get().uri("/api/v1/me/favorites/7").principal(USER_42)).hasStatusOk()
				.bodyJson()
				.extractingPath("$.favorite")
				.isEqualTo(true);
		assertThat(mockMvc.get().uri("/api/v1/me/favorites/8").principal(USER_42)).hasStatusOk()
				.bodyJson()
				.extractingPath("$.favorite")
				.isEqualTo(false);
	}

	@Test
	void addingANewFavoriteIs201() {
		given(favorites.add(42, 7)).willReturn(true);

		var body = assertThat(mockMvc.put().uri("/api/v1/me/favorites/7").principal(USER_42))
				.hasStatus(201)
				.bodyJson();

		body.extractingPath("$.productId").asNumber().isEqualTo(7);
		body.extractingPath("$.favorite").isEqualTo(true);
	}

	@Test
	void addingAnExistingFavoriteIs200() {
		given(favorites.add(42, 7)).willReturn(false);

		assertThat(mockMvc.put().uri("/api/v1/me/favorites/7").principal(USER_42)).hasStatusOk()
				.bodyJson()
				.extractingPath("$.favorite")
				.isEqualTo(true);
	}

	@Test
	void addingAnUnknownProductIsAProblem404() {
		given(favorites.add(42, 99)).willThrow(ResourceNotFoundException.of("Product", 99));

		assertThat(mockMvc.put().uri("/api/v1/me/favorites/99").principal(USER_42)).hasStatus(404)
				.bodyJson()
				.extractingPath("$.title")
				.asString()
				.isEqualTo("Resource not found");
	}

	@Test
	void goingOverTheLimitIsAProblem409() {
		given(favorites.add(42, 7))
				.willThrow(new BusinessRuleException("A user can have at most 200 favorite products"));

		assertThat(mockMvc.put().uri("/api/v1/me/favorites/7").principal(USER_42)).hasStatus(409)
				.bodyJson()
				.extractingPath("$.detail")
				.asString()
				.isEqualTo("A user can have at most 200 favorite products");
	}

	@Test
	void removingIs204WhetherOrNotTheProductWasAFavorite() {
		given(favorites.remove(42, 7)).willReturn(true);
		given(favorites.remove(42, 8)).willReturn(false);

		assertThat(mockMvc.delete().uri("/api/v1/me/favorites/7").principal(USER_42)).hasStatus(204);
		assertThat(mockMvc.delete().uri("/api/v1/me/favorites/8").principal(USER_42)).hasStatus(204);
		verify(favorites).remove(42, 7);
		verify(favorites).remove(42, 8);
	}

	@Test
	void rejectsProductIdsThatCannotExist() {
		assertThat(mockMvc.put().uri("/api/v1/me/favorites/0").principal(USER_42)).hasStatus(400);
		assertThat(mockMvc.put().uri("/api/v1/me/favorites/abc").principal(USER_42)).hasStatus(400);
		assertThat(mockMvc.get().uri("/api/v1/me/favorites/-1").principal(USER_42)).hasStatus(400);
		verifyNoInteractions(favorites);
	}

	@Test
	void withoutASignedInUserTheRequestIs401() {
		assertThat(mockMvc.get().uri("/api/v1/me/favorites")).hasStatus(401);
		assertThat(mockMvc.put().uri("/api/v1/me/favorites/7")).hasStatus(401);
		verifyNoInteractions(favorites);
	}

	@Test
	void aTokenSubjectThatIsNotAUserIdIs401() {
		var notAnId = new UsernamePasswordAuthenticationToken("admin", null, List.of());

		assertThat(mockMvc.put().uri("/api/v1/me/favorites/7").principal(notAnId)).hasStatus(401);
		verify(favorites, never()).add(anyLong(), anyLong());
	}

}
