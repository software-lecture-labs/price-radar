package com.priceradar.alert.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.priceradar.alert.domain.PriceAlert;
import com.priceradar.alert.repository.PriceAlertRepository;
import com.priceradar.common.exception.BusinessRuleException;
import com.priceradar.common.exception.ResourceNotFoundException;

/** Business rules for price alerts. Every public method runs in one database transaction. */
@Service
@Transactional
public class PriceAlertService {

	/** Keeps the alerts page and its query small. */
	public static final int MAX_ALERTS = 50;

	private final PriceAlertRepository alerts;

	public PriceAlertService(PriceAlertRepository alerts) {
		this.alerts = alerts;
	}

	/**
	 * Sets the user's target price for a product: creates the alert, or replaces the target of an existing one.
	 *
	 * @return {@code true} if a new alert was created, {@code false} if an existing one was updated
	 * @throws ResourceNotFoundException if the user or the product does not exist
	 * @throws BusinessRuleException if the target is not positive, or the user already has {@link #MAX_ALERTS}
	 *         alerts and this would be a new one
	 */
	public boolean save(long userId, long productId, BigDecimal targetPrice) {
		if (targetPrice == null || targetPrice.signum() <= 0) {
			throw new BusinessRuleException("The target price must be greater than zero");
		}
		// The lock makes the count below and the insert one step for this user.
		if (!alerts.lockUser(userId)) {
			throw ResourceNotFoundException.of("User", userId);
		}
		if (!alerts.productExists(productId)) {
			throw ResourceNotFoundException.of("Product", productId);
		}
		var isNew = alerts.findTarget(userId, productId).isEmpty();
		if (isNew && alerts.count(userId) >= MAX_ALERTS) {
			throw new BusinessRuleException("A user can have at most %d price alerts".formatted(MAX_ALERTS));
		}
		return alerts.save(userId, productId, targetPrice);
	}

	/**
	 * Removes the user's alert for a product. Removing an alert that does not exist changes nothing.
	 *
	 * @return {@code true} if an alert was removed
	 */
	public boolean remove(long userId, long productId) {
		return alerts.remove(userId, productId);
	}

	/** The user's target price for a product, if they have an alert for it. */
	@Transactional(readOnly = true)
	public Optional<BigDecimal> findTarget(long userId, long productId) {
		return alerts.findTarget(userId, productId);
	}

	@Transactional(readOnly = true)
	public List<PriceAlert> list(long userId) {
		return alerts.findAll(userId);
	}

}
