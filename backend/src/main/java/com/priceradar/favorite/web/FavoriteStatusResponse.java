package com.priceradar.favorite.web;

/** Whether one product is in the signed-in user's favourites. */
public record FavoriteStatusResponse(long productId, boolean favorite) {
}
