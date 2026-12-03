package com.priceradar.alert.web;

import java.math.BigDecimal;

/**
 * Whether the signed-in user has an alert for one product, and its target. {@code targetPrice} is {@code null}, and
 * left out of the JSON, when there is no alert.
 */
public record PriceAlertStatusResponse(long productId, boolean active, BigDecimal targetPrice) {

	static PriceAlertStatusResponse of(long productId, BigDecimal targetPrice) {
		return new PriceAlertStatusResponse(productId, targetPrice != null, targetPrice);
	}

}
