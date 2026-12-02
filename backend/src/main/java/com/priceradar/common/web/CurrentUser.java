package com.priceradar.common.web;

import java.security.Principal;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.BadCredentialsException;

/** Reads the signed-in user's id. The JWT filter puts the token's subject, the user id, in the principal name. */
public final class CurrentUser {

	private CurrentUser() {
	}

	public static long id(Principal principal) {
		if (principal == null || principal.getName() == null) {
			throw new AuthenticationCredentialsNotFoundException("No signed-in user");
		}
		try {
			var id = Long.parseLong(principal.getName());
			if (id <= 0) {
				throw new BadCredentialsException("Token subject is not a user id");
			}
			return id;
		}
		catch (NumberFormatException ex) {
			throw new BadCredentialsException("Token subject is not a user id", ex);
		}
	}

}
