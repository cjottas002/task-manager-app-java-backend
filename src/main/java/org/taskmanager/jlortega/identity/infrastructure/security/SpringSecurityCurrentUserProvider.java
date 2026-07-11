package org.taskmanager.jlortega.identity.infrastructure.security;

import org.taskmanager.jlortega.identity.application.CurrentUserProvider;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public final class SpringSecurityCurrentUserProvider implements CurrentUserProvider {

	@Override
	public UUID requireUserId() {
		return requireUserId(SecurityContextHolder.getContext().getAuthentication());
	}

	@Override
	public UUID requireUserId(Authentication authentication) {
		if (authentication == null || !authentication.isAuthenticated()) {
			throw unauthenticated();
		}

		if (authentication.getPrincipal() instanceof UserPrincipal principal) {
			return principal.userId();
		}
		if (authentication instanceof JwtAuthenticationToken jwtAuthentication) {
			try {
				return UUID.fromString(jwtAuthentication.getToken().getSubject());
			} catch (IllegalArgumentException exception) {
				throw unauthenticated();
			}
		}

		throw unauthenticated();
	}

	private AuthenticationCredentialsNotFoundException unauthenticated() {
		return new AuthenticationCredentialsNotFoundException("No hay un usuario autenticado");
	}
}
