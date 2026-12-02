package com.priceradar.alert.web;

import java.security.Principal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.priceradar.alert.service.PriceAlertService;
import com.priceradar.common.web.CurrentUser;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;

/** The signed-in user's price alerts. SecurityConfig requires authentication for every path here. */
@RestController
@RequestMapping("/api/v1/me/alerts")
@Tag(name = "Price alerts", description = "The signed-in user's price alerts")
public class PriceAlertController {

	private final PriceAlertService alerts;

	public PriceAlertController(PriceAlertService alerts) {
		this.alerts = alerts;
	}

	@GetMapping
	@Operation(summary = "List price alerts, most recently created first, with whether each target is reached")
	public List<PriceAlertResponse> list(Principal principal) {
		return alerts.list(CurrentUser.id(principal)).stream()
				.map(PriceAlertResponse::from)
				.toList();
	}

	@GetMapping("/{productId}")
	@Operation(summary = "The alert for a product, if there is one")
	public PriceAlertStatusResponse status(@PathVariable @Min(1) long productId, Principal principal) {
		var target = alerts.findTarget(CurrentUser.id(principal), productId).orElse(null);
		return PriceAlertStatusResponse.of(productId, target);
	}

	@PutMapping("/{productId}")
	@Operation(summary = "Set the target price for a product; 201 when the alert is new, 200 when it was updated")
	public ResponseEntity<PriceAlertStatusResponse> save(@PathVariable @Min(1) long productId,
			@Valid @RequestBody SetPriceAlertRequest request, Principal principal) {
		var created = alerts.save(CurrentUser.id(principal), productId, request.targetPrice());
		return ResponseEntity.status(created ? HttpStatus.CREATED : HttpStatus.OK)
				.body(PriceAlertStatusResponse.of(productId, request.targetPrice()));
	}

	@DeleteMapping("/{productId}")
	@Operation(summary = "Remove the alert for a product")
	public ResponseEntity<Void> remove(@PathVariable @Min(1) long productId, Principal principal) {
		alerts.remove(CurrentUser.id(principal), productId);
		return ResponseEntity.noContent().build();
	}

}
