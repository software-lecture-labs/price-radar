package com.priceradar.alert.web;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

/** Body of a request that sets a price alert. The limits match the {@code numeric(16, 2)} column. */
public record SetPriceAlertRequest(
		@NotNull @DecimalMin(value = "0.01") @Digits(integer = 14, fraction = 2) BigDecimal targetPrice) {
}
