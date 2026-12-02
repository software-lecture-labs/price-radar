package com.priceradar.favorite.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.priceradar.common.exception.BusinessRuleException;
import com.priceradar.common.exception.ResourceNotFoundException;
import com.priceradar.favorite.domain.Favorite;
import com.priceradar.favorite.repository.FavoriteRepository;

@ExtendWith(MockitoExtension.class)
class FavoriteServiceTest {

	private static final long USER = 42;
	private static final long PRODUCT = 7;

	@Mock
	private FavoriteRepository repository;

	@InjectMocks
	private FavoriteService service;

	@Test
	void addsAProductThatIsNotYetAFavorite() {
		given(repository.lockUser(USER)).willReturn(true);
		given(repository.productExists(PRODUCT)).willReturn(true);
		given(repository.contains(USER, PRODUCT)).willReturn(false);
		given(repository.count(USER)).willReturn(3);
		given(repository.add(USER, PRODUCT)).willReturn(true);

		assertThat(service.add(USER, PRODUCT)).isTrue();

		var order = inOrder(repository);
		order.verify(repository).lockUser(USER);
		order.verify(repository).add(USER, PRODUCT);
	}

	@Test
	void addingAnExistingFavoriteChangesNothing() {
		given(repository.lockUser(USER)).willReturn(true);
		given(repository.productExists(PRODUCT)).willReturn(true);
		given(repository.contains(USER, PRODUCT)).willReturn(true);

		assertThat(service.add(USER, PRODUCT)).isFalse();

		verify(repository, never()).add(anyLong(), anyLong());
	}

	@Test
	void anExistingFavoriteCanBeAddedAgainEvenAtTheLimit() {
		given(repository.lockUser(USER)).willReturn(true);
		given(repository.productExists(PRODUCT)).willReturn(true);
		given(repository.contains(USER, PRODUCT)).willReturn(true);

		assertThat(service.add(USER, PRODUCT)).isFalse();

		verify(repository, never()).count(anyLong());
	}

	@Test
	void rejectsANewFavoriteOnceTheLimitIsReached() {
		given(repository.lockUser(USER)).willReturn(true);
		given(repository.productExists(PRODUCT)).willReturn(true);
		given(repository.contains(USER, PRODUCT)).willReturn(false);
		given(repository.count(USER)).willReturn(FavoriteService.MAX_FAVORITES);

		assertThatThrownBy(() -> service.add(USER, PRODUCT))
				.isInstanceOf(BusinessRuleException.class)
				.hasMessageContaining(String.valueOf(FavoriteService.MAX_FAVORITES));

		verify(repository, never()).add(anyLong(), anyLong());
	}

	@Test
	void acceptsTheLastFavoriteBelowTheLimit() {
		given(repository.lockUser(USER)).willReturn(true);
		given(repository.productExists(PRODUCT)).willReturn(true);
		given(repository.contains(USER, PRODUCT)).willReturn(false);
		given(repository.count(USER)).willReturn(FavoriteService.MAX_FAVORITES - 1);
		given(repository.add(USER, PRODUCT)).willReturn(true);

		assertThat(service.add(USER, PRODUCT)).isTrue();
	}

	@Test
	void anUnknownUserIsNotFound() {
		given(repository.lockUser(USER)).willReturn(false);

		assertThatThrownBy(() -> service.add(USER, PRODUCT))
				.isInstanceOf(ResourceNotFoundException.class)
				.hasMessage("User not found: 42");

		verify(repository, never()).productExists(anyLong());
		verify(repository, never()).add(anyLong(), anyLong());
	}

	@Test
	void anUnknownProductIsNotFound() {
		given(repository.lockUser(USER)).willReturn(true);
		given(repository.productExists(PRODUCT)).willReturn(false);

		assertThatThrownBy(() -> service.add(USER, PRODUCT))
				.isInstanceOf(ResourceNotFoundException.class)
				.hasMessage("Product not found: 7");

		verify(repository, never()).add(anyLong(), anyLong());
	}

	@Test
	void removeReportsWhetherARowWasDeleted() {
		given(repository.remove(USER, PRODUCT)).willReturn(true);
		given(repository.remove(USER, 8)).willReturn(false);

		assertThat(service.remove(USER, PRODUCT)).isTrue();
		assertThat(service.remove(USER, 8)).isFalse();
	}

	@Test
	void isFavoriteAsksTheRepository() {
		given(repository.contains(USER, PRODUCT)).willReturn(true);

		assertThat(service.isFavorite(USER, PRODUCT)).isTrue();
		assertThat(service.isFavorite(USER, 8)).isFalse();
	}

	@Test
	void listReturnsTheRepositoryRowsInOrder() {
		var newer = favorite(PRODUCT, "Telefon", new BigDecimal("90.00"), Instant.parse("2026-11-02T10:00:00Z"));
		var older = favorite(8, "Kulaklık", null, Instant.parse("2026-11-01T10:00:00Z"));
		given(repository.findAll(USER)).willReturn(List.of(newer, older));

		assertThat(service.list(USER)).containsExactly(newer, older);
	}

	@Test
	void aFavoriteWithoutAnObservationHasNoPrice() {
		assertThat(favorite(PRODUCT, "Telefon", null, Instant.EPOCH).hasPrice()).isFalse();
		assertThat(favorite(PRODUCT, "Telefon", BigDecimal.TEN, Instant.EPOCH).hasPrice()).isTrue();
	}

	private static Favorite favorite(long productId, String title, BigDecimal price, Instant addedAt) {
		return new Favorite(productId, title, null, null, "trendyol", "Trendyol", price, null, null, addedAt);
	}

}
