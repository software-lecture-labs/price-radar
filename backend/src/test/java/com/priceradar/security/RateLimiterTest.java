package com.priceradar.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

class RateLimiterTest {

	private static final Duration WINDOW = Duration.ofMinutes(15);
	private static final int MAX = 3;
	private static final String KEY = "login:ayse@example.com";

	private Instant now = Instant.parse("2026-11-24T10:00:00Z");
	private final RateLimiter limiter = new RateLimiter(WINDOW, () -> now);

	@Test
	void allowsTheMaximumThenRefuses() {
		useUpAttempts(KEY);

		assertThatThrownBy(() -> limiter.acquire(KEY, MAX)).isInstanceOf(RateLimitExceededException.class);
	}

	@Test
	void aRefusalSaysWhenTheWindowEnds() {
		useUpAttempts(KEY);
		now = now.plus(Duration.ofMinutes(5));

		assertThatThrownBy(() -> limiter.acquire(KEY, MAX))
				.isInstanceOfSatisfying(RateLimitExceededException.class,
						ex -> assertThat(ex.retryAfterSeconds()).isEqualTo(Duration.ofMinutes(10).toSeconds()));
	}

	@Test
	void retryAfterIsRoundedUpToWholeSeconds() {
		assertThat(new RateLimitExceededException(Duration.ofMillis(1500)).retryAfterSeconds()).isEqualTo(2);
		assertThat(new RateLimitExceededException(Duration.ZERO).retryAfterSeconds()).isEqualTo(1);
	}

	@Test
	void aNewWindowStartsOnceTheOldOneEnds() {
		useUpAttempts(KEY);
		now = now.plus(WINDOW);

		assertThatCode(() -> limiter.acquire(KEY, MAX)).doesNotThrowAnyException();
	}

	@Test
	void keysAreCountedSeparately() {
		useUpAttempts(KEY);

		assertThatCode(() -> limiter.acquire("login:mehmet@example.com", MAX)).doesNotThrowAnyException();
		assertThatCode(() -> limiter.acquire("register:ayse@example.com", MAX)).doesNotThrowAnyException();
	}

	@Test
	void resetStartsTheKeyOver() {
		useUpAttempts(KEY);

		limiter.reset(KEY);

		assertThatCode(() -> useUpAttempts(KEY)).doesNotThrowAnyException();
	}

	@Test
	void refusedAttemptsDoNotExtendTheWindow() {
		useUpAttempts(KEY);
		for (int i = 0; i < 100; i++) {
			assertThatThrownBy(() -> limiter.acquire(KEY, MAX)).isInstanceOf(RateLimitExceededException.class);
		}
		now = now.plus(WINDOW);

		assertThatCode(() -> limiter.acquire(KEY, MAX)).doesNotThrowAnyException();
	}

	@Test
	void endedWindowsAreForgotten() {
		for (int i = 0; i < 50; i++) {
			limiter.acquire("login:user" + i + "@example.com", MAX);
		}
		assertThat(limiter.trackedKeys()).isEqualTo(50);

		now = now.plus(WINDOW);
		limiter.acquire(KEY, MAX);

		assertThat(limiter.trackedKeys()).isEqualTo(1);
	}

	private void useUpAttempts(String key) {
		for (int i = 0; i < MAX; i++) {
			limiter.acquire(key, MAX);
		}
	}

}
