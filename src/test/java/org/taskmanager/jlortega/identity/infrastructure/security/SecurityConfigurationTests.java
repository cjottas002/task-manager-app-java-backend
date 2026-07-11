package org.taskmanager.jlortega.identity.infrastructure.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AuthenticationEventPublisher;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SecurityConfigurationTests {

	@Test
	void shouldPublishSuccessfulAuthenticationFromProviderManager() {
		// Arrange
		var provider = mock(DaoAuthenticationProvider.class);
		var eventPublisher = mock(AuthenticationEventPublisher.class);
		var request = UsernamePasswordAuthenticationToken.unauthenticated("learner", "secret");
		var authenticated = UsernamePasswordAuthenticationToken.authenticated("learner", "secret", List.of());
		when(provider.supports(UsernamePasswordAuthenticationToken.class)).thenReturn(true);
		when(provider.authenticate(request)).thenReturn(authenticated);
		var manager = new SecurityConfiguration().authenticationManager(provider, eventPublisher);

		// Act
		manager.authenticate(request);

		// Assert
		verify(eventPublisher).publishAuthenticationSuccess(authenticated);
	}

	@Test
	void shouldPublishFailedAuthenticationFromProviderManager() {
		// Arrange
		var provider = mock(DaoAuthenticationProvider.class);
		var eventPublisher = mock(AuthenticationEventPublisher.class);
		var request = UsernamePasswordAuthenticationToken.unauthenticated("learner", "wrong-secret");
		var failure = new BadCredentialsException("Invalid credentials");
		when(provider.supports(UsernamePasswordAuthenticationToken.class)).thenReturn(true);
		when(provider.authenticate(request)).thenThrow(failure);
		var manager = new SecurityConfiguration().authenticationManager(provider, eventPublisher);

		// Act / Assert
		assertThatThrownBy(() -> manager.authenticate(request)).isSameAs(failure);
		verify(eventPublisher).publishAuthenticationFailure(failure, request);
	}
}
