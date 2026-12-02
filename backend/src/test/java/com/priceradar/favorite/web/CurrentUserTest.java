package com.priceradar.favorite.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

class CurrentUserTest {

	@Test
	void readsTheUserIdFromThePrincipalName() {
		assertThat(CurrentUser.id(token("42"))).isEqualTo(42);
		assertThat(CurrentUser.id(token("9007199254740993"))).isEqualTo(9007199254740993L);
	}

	@Test
	void aMissingPrincipalMeansNotSignedIn() {
		assertThatThrownBy(() -> CurrentUser.id(null))
				.isInstanceOf(AuthenticationCredentialsNotFoundException.class);
	}

	@Test
	void aSubjectThatIsNotAPositiveNumberIsRejected() {
		assertThatThrownBy(() -> CurrentUser.id(token("admin"))).isInstanceOf(BadCredentialsException.class);
		assertThatThrownBy(() -> CurrentUser.id(token(""))).isInstanceOf(BadCredentialsException.class);
		assertThatThrownBy(() -> CurrentUser.id(token("0"))).isInstanceOf(BadCredentialsException.class);
		assertThatThrownBy(() -> CurrentUser.id(token("-5"))).isInstanceOf(BadCredentialsException.class);
		assertThatThrownBy(() -> CurrentUser.id(token("99999999999999999999")))
				.isInstanceOf(BadCredentialsException.class);
	}

	private static UsernamePasswordAuthenticationToken token(String subject) {
		return new UsernamePasswordAuthenticationToken(subject, null, List.of());
	}

}
