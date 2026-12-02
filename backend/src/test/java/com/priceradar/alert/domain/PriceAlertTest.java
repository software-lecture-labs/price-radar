package com.priceradar.alert.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;

import org.junit.jupiter.api.Test;

class PriceAlertTest {

	@Test
	void isReachedWhenThePriceDropsToTheTarget() {
		assertThat(alert("15000.00", "14999.99").isReached()).isTrue();
		assertThat(alert("15000.00", "15000.00").isReached()).isTrue();
	}

	@Test
	void isNotReachedWhileThePriceIsAboveTheTarget() {
		assertThat(alert("15000.00", "15000.01").isReached()).isFalse();
	}

	@Test
	void comparesValuesNotScale() {
		assertThat(alert("15000", "15000.00").isReached()).isTrue();
	}

	@Test
	void aProductWithoutAPriceIsNeverReached() {
		assertThat(alert("15000.00", null).isReached()).isFalse();
	}

	private static PriceAlert alert(String target, String current) {
		return new PriceAlert(7, "Telefon", null, null, "trendyol", "Trendyol", new BigDecimal(target),
				current == null ? null : new BigDecimal(current), current == null ? null : "TRY", null,
				Instant.parse("2026-12-01T10:00:00Z"));
	}

}
