package com.priceradar.security;

import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.priceradar.config.RateLimitProperties;

/**
 * Counts attempts per key in fixed windows that start with the key's first attempt. Callers choose the key (for
 * example {@code "login:" + email}) and the number of attempts it gets.
 *
 * <p>Counters are kept in memory: they reset when the application restarts, and with more than one backend
 * instance each instance would count on its own. That is enough for a single backend; running several would need a
 * shared store for the counters.</p>
 */
@Component
public class RateLimiter {

	private final Duration window;
	private final InstantSource clock;
	private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
	private final AtomicReference<Instant> nextCleanup;

	@Autowired
	public RateLimiter(RateLimitProperties properties) {
		this(properties.window(), InstantSource.system());
	}

	RateLimiter(Duration window, InstantSource clock) {
		this.window = window;
		this.clock = clock;
		this.nextCleanup = new AtomicReference<>(clock.instant().plus(window));
	}

	/**
	 * Counts an attempt for the key. The attempt is counted before the caller does its work, so requests sent at the
	 * same moment cannot all get through before any of them is counted.
	 *
	 * @throws RateLimitExceededException if the key has already used {@code maxAttempts} in the current window
	 */
	public void acquire(String key, int maxAttempts) {
		var now = clock.instant();
		removeEndedWindows(now);
		var current = windows.compute(key, (k, existing) -> existing == null || existing.hasEnded(now)
				? new Window(now.plus(window), 1)
				: existing.withAnotherAttempt(maxAttempts));
		if (current.attempts() > maxAttempts) {
			throw new RateLimitExceededException(Duration.between(now, current.endsAt()));
		}
	}

	/** Forgets the key's attempts, for example after a successful sign-in. */
	public void reset(String key) {
		windows.remove(key);
	}

	int trackedKeys() {
		return windows.size();
	}

	/** Runs at most once per window, so memory holds only recent keys and no request pays for a full scan. */
	private void removeEndedWindows(Instant now) {
		var due = nextCleanup.get();
		if (!now.isBefore(due) && nextCleanup.compareAndSet(due, now.plus(window))) {
			windows.values().removeIf(counted -> counted.hasEnded(now));
		}
	}

	private record Window(Instant endsAt, int attempts) {

		boolean hasEnded(Instant now) {
			return !now.isBefore(endsAt);
		}

		/** Stops one past the limit, so a long stream of refused attempts cannot overflow the counter. */
		Window withAnotherAttempt(int maxAttempts) {
			return new Window(endsAt, Math.min(attempts + 1, maxAttempts + 1));
		}

	}

}
