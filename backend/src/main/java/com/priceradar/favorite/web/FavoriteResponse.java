package com.priceradar.favorite.web;

import java.math.BigDecimal;
import java.time.Instant;

import com.priceradar.favorite.domain.Favorite;
import com.priceradar.product.StoreRef;

/** API shape of one favourite. Kept apart from the domain record so the two can change independently. */
public record FavoriteResponse(
		long productId,
		String title,
		String brand,
		String imageUrl,
		StoreRef store,
		BigDecimal price,
		String currency,
		Boolean inStock,
		Instant addedAt) {

	static FavoriteResponse from(Favorite favorite) {
		return new FavoriteResponse(
				favorite.productId(),
				favorite.title(),
				favorite.brand(),
				favorite.imageUrl(),
				new StoreRef(favorite.storeCode(), favorite.storeName()),
				favorite.price(),
				favorite.currency(),
				favorite.inStock(),
				favorite.addedAt());
	}

}
