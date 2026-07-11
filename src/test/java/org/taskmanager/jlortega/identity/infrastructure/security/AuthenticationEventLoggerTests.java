package org.taskmanager.jlortega.identity.infrastructure.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class AuthenticationEventLoggerTests {

	private final AuthenticationEventLogger eventLogger = new AuthenticationEventLogger();

	@Test
	void shouldLogSuccessfulPasswordAuthenticationWithoutCredentials(CapturedOutput output) {
		// Arrange
		var authentication = UsernamePasswordAuthenticationToken.authenticated(
				"learner",
				"super-secret-password",
				List.of());
		var event = new AuthenticationSuccessEvent(authentication);

		// Act
		eventLogger.onAuthenticationSuccess(event);

		// Assert
		assertThat(output).contains("Autenticación por contraseña correcta para usuario learner");
		assertThat(output).doesNotContain("super-secret-password");
	}

	@Test
	void shouldLogFailedPasswordAuthenticationWithoutSensitiveDetails(CapturedOutput output) {
		// Arrange
		var authentication = UsernamePasswordAuthenticationToken.unauthenticated(
				"learner",
				"wrong-secret-password");
		var event = new AuthenticationFailureBadCredentialsEvent(
				authentication,
				new BadCredentialsException("internal-authentication-detail"));

		// Act
		eventLogger.onAuthenticationFailure(event);

		// Assert
		assertThat(output).contains("Autenticación por contraseña fallida para usuario learner");
		assertThat(output).doesNotContain("wrong-secret-password", "internal-authentication-detail");
	}

	@Test
	void shouldIgnoreJwtAuthentication(CapturedOutput output) {
		// Arrange
		var jwt = Jwt.withTokenValue("sensitive-jwt")
				.header("alg", "RS256")
				.subject("01980c1d-0a40-7000-8000-000000000101")
				.issuedAt(Instant.parse("2026-07-11T08:00:00Z"))
				.expiresAt(Instant.parse("2026-07-11T08:15:00Z"))
				.build();
		var event = new AuthenticationSuccessEvent(new JwtAuthenticationToken(jwt));

		// Act
		eventLogger.onAuthenticationSuccess(event);

		// Assert
		assertThat(output).doesNotContain("Autenticación por contraseña", "sensitive-jwt");
	}

	@Test
	void shouldNeutralizeControlCharactersInUsername(CapturedOutput output) {
		// Arrange
		var authentication = UsernamePasswordAuthenticationToken.unauthenticated(
				"learner\nFAKE_LOG_ENTRY",
				"wrong-password");
		var event = new AuthenticationFailureBadCredentialsEvent(
				authentication,
				new BadCredentialsException("bad credentials"));

		// Act
		eventLogger.onAuthenticationFailure(event);

		// Assert
		assertThat(output).contains("usuario learner_FAKE_LOG_ENTRY");
		assertThat(output).doesNotContain("learner\nFAKE_LOG_ENTRY", "wrong-password");
	}
}
