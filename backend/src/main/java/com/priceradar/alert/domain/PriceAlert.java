package com.priceradar.alert.domain;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * A price alert with the product's current price. {@code currentPrice}, {@code currency} and {@code inStock} are
 * {@code null} when the product has no price observation yet.
 */
public record PriceAlert(
		long productId,
		String title,
		String brand,
		String imageUrl,
		String storeCode,
		String storeName,
		BigDecimal targetPrice,
		BigDecimal currentPrice,
		String currency,
		Boolean inStock,
		Instant createdAt) {

	/** An alert is reached once the current price is at or below the target. A product without a price never is. */
	public boolean isReached() {
		return currentPrice != null && currentPrice.compareTo(targetPrice) <= 0;
	}

}
