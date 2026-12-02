package com.priceradar.alert.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.priceradar.alert.domain.PriceAlert;
import com.priceradar.alert.service.PriceAlertService;
import com.priceradar.common.exception.BusinessRuleException;
import com.priceradar.common.exception.ResourceNotFoundException;

@WebMvcTest(PriceAlertController.class)
@AutoConfigureMockMvc(addFilters = false)
class PriceAlertControllerTest {

	// What JwtAuthenticationFilter puts in the security context: the token subject is the user id.
	private static final UsernamePasswordAuthenticationToken USER_42 = new UsernamePasswordAuthenticationToken("42",
			null, List.of());

	private static final BigDecimal TARGET = new BigDecimal("15000.00");

	private static final PriceAlert REACHED = new PriceAlert(7, "Apple iPhone 17 Pro Max 256 GB", "Apple",
			"https://cdn.example.com/p.jpg", "hepsiburada", "Hepsiburada", new BigDecimal("120000.00"),
			new BigDecimal("115199.00"), "TRY", true, Instant.parse("2026-12-01T12:00:00Z"));

	private static final PriceAlert UNPRICED = new PriceAlert(8, "Kablosuz Kulaklık", null, null, "trendyol",
			"Trendyol", new BigDecimal("500.00"), null, null, null, Instant.parse("2026-11-30T12:00:00Z"));

	@Autowired
	private MockMvcTester mockMvc;

	@MockitoBean
	private PriceAlertService alerts;

	@Test
	void listsTheSignedInUsersAlertsWithWhetherTheyAreReached() {
		given(alerts.list(42)).willReturn(List.of(REACHED, UNPRICED));

		var body = assertThat(mockMvc.get().uri("/api/v1/me/alerts").principal(USER_42))
				.hasStatusOk()
				.bodyJson();

		body.extractingPath("$").asArray().hasSize(2);
		body.extractingPath("$[0].productId").asNumber().isEqualTo(7);
		body.extractingPath("$[0].store.code").asString().isEqualTo("hepsiburada");
		body.extractingPath("$[0].targetPrice").asNumber()
				.satisfies(price -> assertThat(price.doubleValue()).isEqualTo(120000.0));
		body.extractingPath("$[0].currentPrice").asNumber()
				.satisfies(price -> assertThat(price.doubleValue()).isEqualTo(115199.0));
		body.extractingPath("$[0].reached").isEqualTo(true);
		body.extractingPath("$[0].createdAt").asString().isEqualTo("2026-12-01T12:00:00Z");
		body.extractingPath("$[1].reached").isEqualTo(false);
		body.doesNotHavePath("$[1].currentPrice");
	}

	@Test
	void reportsTheAlertForAProduct() {
		given(alerts.findTarget(42, 7)).willReturn(Optional.of(TARGET));
		given(alerts.findTarget(42, 8)).willReturn(Optional.empty());

		var withAlert = assertThat(mockMvc.get().uri("/api/v1/me/alerts/7").principal(USER_42))
				.hasStatusOk()
				.bodyJson();
		withAlert.extractingPath("$.active").isEqualTo(true);
		withAlert.extractingPath("$.targetPrice").asNumber()
				.satisfies(price -> assertThat(price.doubleValue()).isEqualTo(15000.0));

		var withoutAlert = assertThat(mockMvc.get().uri("/api/v1/me/alerts/8").principal(USER_42))
				.hasStatusOk()
				.bodyJson();
		withoutAlert.extractingPath("$.active").isEqualTo(false);
		withoutAlert.doesNotHavePath("$.targetPrice");
	}

	@Test
	void creatingAnAlertIs201AndUpdatingIs200() {
		given(alerts.save(42, 7, TARGET)).willReturn(true);
		given(alerts.save(42, 8, TARGET)).willReturn(false);

		assertThat(put("/api/v1/me/alerts/7", "{\"targetPrice\": 15000.00}")).hasStatus(201)
				.bodyJson()
				.extractingPath("$.active")
				.isEqualTo(true);
		assertThat(put("/api/v1/me/alerts/8", "{\"targetPrice\": 15000.00}")).hasStatusOk();
	}

	@Test
	void rejectsTargetsThatAreMissingNotPositiveOrTooPrecise() {
		assertThat(put("/api/v1/me/alerts/7", "{}")).hasStatus(400);
		assertThat(put("/api/v1/me/alerts/7", "{\"targetPrice\": 0}")).hasStatus(400);
		assertThat(put("/api/v1/me/alerts/7", "{\"targetPrice\": -10}")).hasStatus(400);
		assertThat(put("/api/v1/me/alerts/7", "{\"targetPrice\": 10.999}")).hasStatus(400);
		assertThat(put("/api/v1/me/alerts/7", "{\"targetPrice\": 100000000000000}")).hasStatus(400);
		assertThat(put("/api/v1/me/alerts/7", "not json")).hasStatus(400);
		verifyNoInteractions(alerts);
	}

	@Test
	void anUnknownProductIsAProblem404() {
		given(alerts.save(42, 99, TARGET)).willThrow(ResourceNotFoundException.of("Product", 99));

		assertThat(put("/api/v1/me/alerts/99", "{\"targetPrice\": 15000.00}")).hasStatus(404)
				.bodyJson()
				.extractingPath("$.title")
				.asString()
				.isEqualTo("Resource not found");
	}

	@Test
	void goingOverTheLimitIsAProblem409() {
		given(alerts.save(42, 7, TARGET))
				.willThrow(new BusinessRuleException("A user can have at most 50 price alerts"));

		assertThat(put("/api/v1/me/alerts/7", "{\"targetPrice\": 15000.00}")).hasStatus(409)
				.bodyJson()
				.extractingPath("$.detail")
				.asString()
				.isEqualTo("A user can have at most 50 price alerts");
	}

	@Test
	void removingIs204WhetherOrNotThereWasAnAlert() {
		given(alerts.remove(42, 7)).willReturn(true);
		given(alerts.remove(42, 8)).willReturn(false);

		assertThat(mockMvc.delete().uri("/api/v1/me/alerts/7").principal(USER_42)).hasStatus(204);
		assertThat(mockMvc.delete().uri("/api/v1/me/alerts/8").principal(USER_42)).hasStatus(204);
		verify(alerts).remove(42, 7);
		verify(alerts).remove(42, 8);
	}

	@Test
	void rejectsProductIdsThatCannotExist() {
		assertThat(put("/api/v1/me/alerts/0", "{\"targetPrice\": 10}")).hasStatus(400);
		assertThat(mockMvc.get().uri("/api/v1/me/alerts/abc").principal(USER_42)).hasStatus(400);
		assertThat(mockMvc.delete().uri("/api/v1/me/alerts/-1").principal(USER_42)).hasStatus(400);
		verifyNoInteractions(alerts);
	}

	@Test
	void withoutASignedInUserTheRequestIs401() {
		assertThat(mockMvc.get().uri("/api/v1/me/alerts")).hasStatus(401);
		assertThat(mockMvc.put()
				.uri("/api/v1/me/alerts/7")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"targetPrice\": 10}")).hasStatus(401);
		verify(alerts, never()).save(anyLong(), anyLong(), any());
	}

	private MvcTestResult put(String uri, String json) {
		return mockMvc.put()
				.uri(uri)
				.principal(USER_42)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json)
				.exchange();
	}

}
