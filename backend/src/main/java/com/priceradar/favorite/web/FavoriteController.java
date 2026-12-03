package com.priceradar.favorite.web;

import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.priceradar.common.web.CurrentUser;
import com.priceradar.favorite.service.FavoriteService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Min;

/** The signed-in user's favourite products. SecurityConfig requires authentication for every path here. */
@RestController
@RequestMapping("/api/v1/me/favorites")
@Tag(name = "Favorites", description = "The signed-in user's favourite products")
public class FavoriteController {

	private final FavoriteService favorites;

	public FavoriteController(FavoriteService favorites) {
		this.favorites = favorites;
	}

	@GetMapping
	@Operation(summary = "List favourites, most recently added first")
	public List<FavoriteResponse> list(Principal principal) {
		return favorites.list(CurrentUser.id(principal)).stream()
				.map(FavoriteResponse::from)
				.toList();
	}

	@GetMapping("/{productId}")
	@Operation(summary = "Whether a product is a favourite")
	public FavoriteStatusResponse status(@PathVariable @Min(1) long productId, Principal principal) {
		return new FavoriteStatusResponse(productId, favorites.isFavorite(CurrentUser.id(principal), productId));
	}

	@PutMapping("/{productId}")
	@Operation(summary = "Add a product to favourites; 201 when added, 200 when it already was one")
	public ResponseEntity<FavoriteStatusResponse> add(@PathVariable @Min(1) long productId, Principal principal) {
		var added = favorites.add(CurrentUser.id(principal), productId);
		return ResponseEntity.status(added ? HttpStatus.CREATED : HttpStatus.OK)
				.body(new FavoriteStatusResponse(productId, true));
	}

	@DeleteMapping("/{productId}")
	@Operation(summary = "Remove a product from favourites")
	public ResponseEntity<Void> remove(@PathVariable @Min(1) long productId, Principal principal) {
		favorites.remove(CurrentUser.id(principal), productId);
		return ResponseEntity.noContent().build();
	}

}
