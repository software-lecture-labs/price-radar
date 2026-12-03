package com.priceradar.favorite.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.priceradar.common.exception.BusinessRuleException;
import com.priceradar.common.exception.ResourceNotFoundException;
import com.priceradar.favorite.domain.Favorite;
import com.priceradar.favorite.repository.FavoriteRepository;

/** Business rules for favourites. Every public method runs in one database transaction. */
@Service
@Transactional
public class FavoriteService {

	/** Keeps the favourites page and its query small. */
	public static final int MAX_FAVORITES = 200;

	private final FavoriteRepository favorites;

	public FavoriteService(FavoriteRepository favorites) {
		this.favorites = favorites;
	}

	/**
	 * Adds a product to the user's favourites. Adding a product that is already a favourite changes nothing.
	 *
	 * @return {@code true} if the product was added, {@code false} if it was already a favourite
	 * @throws ResourceNotFoundException if the user or the product does not exist
	 * @throws BusinessRuleException if the user already has {@link #MAX_FAVORITES} favourites
	 */
	public boolean add(long userId, long productId) {
		// The lock makes the count below and the insert one step for this user.
		if (!favorites.lockUser(userId)) {
			throw ResourceNotFoundException.of("User", userId);
		}
		if (!favorites.productExists(productId)) {
			throw ResourceNotFoundException.of("Product", productId);
		}
		if (favorites.contains(userId, productId)) {
			return false;
		}
		if (favorites.count(userId) >= MAX_FAVORITES) {
			throw new BusinessRuleException("A user can have at most %d favorite products".formatted(MAX_FAVORITES));
		}
		return favorites.add(userId, productId);
	}

	/**
	 * Removes a product from the user's favourites. Removing a product that is not a favourite changes nothing.
	 *
	 * @return {@code true} if the product was removed
	 */
	public boolean remove(long userId, long productId) {
		return favorites.remove(userId, productId);
	}

	@Transactional(readOnly = true)
	public boolean isFavorite(long userId, long productId) {
		return favorites.contains(userId, productId);
	}

	@Transactional(readOnly = true)
	public List<Favorite> list(long userId) {
		return favorites.findAll(userId);
	}

}
