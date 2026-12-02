package com.priceradar.alert.web;

import java.math.BigDecimal;
import java.time.Instant;

import com.priceradar.alert.domain.PriceAlert;
import com.priceradar.product.StoreRef;

/** API shape of one price alert. Kept apart from the domain record so the two can change independently. */
public record PriceAlertResponse(
		long productId,
		String title,
		String brand,
		String imageUrl,
		StoreRef store,
		BigDecimal targetPrice,
		BigDecimal currentPrice,
		String currency,
		Boolean inStock,
		boolean reached,
		Instant createdAt) {

	static PriceAlertResponse from(PriceAlert alert) {
		return new PriceAlertResponse(
				alert.productId(),
				alert.title(),
				alert.brand(),
				alert.imageUrl(),
				new StoreRef(alert.storeCode(), alert.storeName()),
				alert.targetPrice(),
				alert.currentPrice(),
				alert.currency(),
				alert.inStock(),
				alert.isReached(),
				alert.createdAt());
	}

}
