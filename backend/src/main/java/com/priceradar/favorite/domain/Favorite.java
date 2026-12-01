package com.priceradar.favorite.domain;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * A product a user has marked as a favourite, with its current price. {@code price}, {@code currency} and
 * {@code inStock} are {@code null} when the product has no price observation yet.
 */
public record Favorite(
		long productId,
		String title,
		String brand,
		String imageUrl,
		String storeCode,
		String storeName,
		BigDecimal price,
		String currency,
		Boolean inStock,
		Instant addedAt) {

	public boolean hasPrice() {
		return price != null;
	}

}
