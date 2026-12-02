package com.priceradar.alert.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.priceradar.alert.domain.PriceAlert;
import com.priceradar.alert.repository.PriceAlertRepository;
import com.priceradar.common.exception.BusinessRuleException;
import com.priceradar.common.exception.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
class PriceAlertServiceTest {

	private static final long USER = 42;
	private static final long PRODUCT = 7;
	private static final BigDecimal TARGET = new BigDecimal("15000.00");

	@Mock
	private PriceAlertRepository repository;

	@InjectMocks
	private PriceAlertService service;

	@Test
	void createsANewAlertUnderTheUserLock() {
		given(repository.lockUser(USER)).willReturn(true);
		given(repository.productExists(PRODUCT)).willReturn(true);
		given(repository.findTarget(USER, PRODUCT)).willReturn(Optional.empty());
		given(repository.count(USER)).willReturn(3);
		given(repository.save(USER, PRODUCT, TARGET)).willReturn(true);

		assertThat(service.save(USER, PRODUCT, TARGET)).isTrue();

		var order = inOrder(repository);
		order.verify(repository).lockUser(USER);
		order.verify(repository).save(USER, PRODUCT, TARGET);
	}

	@Test
	void changingTheTargetOfAnExistingAlertWorksEvenAtTheLimit() {
		given(repository.lockUser(USER)).willReturn(true);
		given(repository.productExists(PRODUCT)).willReturn(true);
		given(repository.findTarget(USER, PRODUCT)).willReturn(Optional.of(new BigDecimal("16000.00")));
		given(repository.save(USER, PRODUCT, TARGET)).willReturn(false);

		assertThat(service.save(USER, PRODUCT, TARGET)).isFalse();

		verify(repository, never()).count(anyLong());
	}

	@Test
	void rejectsANewAlertOnceTheLimitIsReached() {
		given(repository.lockUser(USER)).willReturn(true);
		given(repository.productExists(PRODUCT)).willReturn(true);
		given(repository.findTarget(USER, PRODUCT)).willReturn(Optional.empty());
		given(repository.count(USER)).willReturn(PriceAlertService.MAX_ALERTS);

		assertThatThrownBy(() -> service.save(USER, PRODUCT, TARGET))
				.isInstanceOf(BusinessRuleException.class)
				.hasMessageContaining(String.valueOf(PriceAlertService.MAX_ALERTS));

		verify(repository, never()).save(anyLong(), anyLong(), any());
	}

	@Test
	void acceptsTheLastAlertBelowTheLimit() {
		given(repository.lockUser(USER)).willReturn(true);
		given(repository.productExists(PRODUCT)).willReturn(true);
		given(repository.findTarget(USER, PRODUCT)).willReturn(Optional.empty());
		given(repository.count(USER)).willReturn(PriceAlertService.MAX_ALERTS - 1);
		given(repository.save(USER, PRODUCT, TARGET)).willReturn(true);

		assertThat(service.save(USER, PRODUCT, TARGET)).isTrue();
	}

	@Test
	void aTargetThatIsNotPositiveIsRejectedBeforeTouchingTheDatabase() {
		assertThatThrownBy(() -> service.save(USER, PRODUCT, BigDecimal.ZERO))
				.isInstanceOf(BusinessRuleException.class);
		assertThatThrownBy(() -> service.save(USER, PRODUCT, new BigDecimal("-1")))
				.isInstanceOf(BusinessRuleException.class);
		assertThatThrownBy(() -> service.save(USER, PRODUCT, null))
				.isInstanceOf(BusinessRuleException.class);

		verifyNoInteractions(repository);
	}

	@Test
	void anUnknownUserIsNotFound() {
		given(repository.lockUser(USER)).willReturn(false);

		assertThatThrownBy(() -> service.save(USER, PRODUCT, TARGET))
				.isInstanceOf(ResourceNotFoundException.class)
				.hasMessage("User not found: 42");

		verify(repository, never()).productExists(anyLong());
		verify(repository, never()).save(anyLong(), anyLong(), any());
	}

	@Test
	void anUnknownProductIsNotFound() {
		given(repository.lockUser(USER)).willReturn(true);
		given(repository.productExists(PRODUCT)).willReturn(false);

		assertThatThrownBy(() -> service.save(USER, PRODUCT, TARGET))
				.isInstanceOf(ResourceNotFoundException.class)
				.hasMessage("Product not found: 7");

		verify(repository, never()).save(anyLong(), anyLong(), any());
	}

	@Test
	void removeReportsWhetherAnAlertWasDeleted() {
		given(repository.remove(USER, PRODUCT)).willReturn(true);
		given(repository.remove(USER, 8)).willReturn(false);

		assertThat(service.remove(USER, PRODUCT)).isTrue();
		assertThat(service.remove(USER, 8)).isFalse();
	}

	@Test
	void findTargetAndListAskTheRepository() {
		var alert = new PriceAlert(PRODUCT, "Telefon", null, null, "trendyol", "Trendyol", TARGET,
				new BigDecimal("14999.00"), "TRY", true, Instant.parse("2026-12-01T10:00:00Z"));
		given(repository.findTarget(USER, PRODUCT)).willReturn(Optional.of(TARGET));
		given(repository.findAll(USER)).willReturn(List.of(alert));

		assertThat(service.findTarget(USER, PRODUCT)).contains(TARGET);
		assertThat(service.list(USER)).containsExactly(alert);
	}

}
