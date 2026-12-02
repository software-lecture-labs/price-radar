package com.priceradar.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Attempt limits for the sign-in endpoints, counted per account or session; {@link com.priceradar.auth.AuthService}
 * explains why not per IP address.
 *
 * @param window how long a window lasts, counted from its first attempt
 * @param loginAttempts failed sign-ins allowed per email address in one window; a successful sign-in starts over
 * @param registerAttempts registrations allowed per email address in one window
 * @param refreshAttempts refreshes allowed per refresh token in one window; the frontend may refresh several times at
 * once (prefetches, several tabs), so this is higher than the others
 */
@Validated
@ConfigurationProperties(prefix = "app.security.rate-limit")
public record RateLimitProperties(
		@NotNull Duration window,
		@Positive int loginAttempts,
		@Positive int registerAttempts,
		@Positive int refreshAttempts) {
}
