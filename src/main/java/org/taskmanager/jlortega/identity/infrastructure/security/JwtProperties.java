package org.taskmanager.jlortega.identity.infrastructure.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.core.io.Resource;

import java.time.Duration;
import java.util.Objects;

@ConfigurationProperties("task-manager.security.jwt")
public record JwtProperties(
		String issuer,
		String audience,
		Duration accessTokenTtl,
		Duration refreshTokenTtl,
		Resource privateKey,
		Resource publicKey) {

	public JwtProperties {
		if (issuer == null || issuer.isBlank()) {
			throw new IllegalArgumentException("El emisor JWT es obligatorio");
		}
		if (audience == null || audience.isBlank()) {
			throw new IllegalArgumentException("La audiencia JWT es obligatoria");
		}
		validateDuration(accessTokenTtl, "access token");
		validateDuration(refreshTokenTtl, "refresh token");
		Objects.requireNonNull(privateKey, "La clave privada JWT es obligatoria");
		Objects.requireNonNull(publicKey, "La clave pública JWT es obligatoria");
	}

	private static void validateDuration(Duration duration, String tokenName) {
		Objects.requireNonNull(duration, "La duración del " + tokenName + " es obligatoria");
		if (duration.isNegative() || duration.isZero()) {
			throw new IllegalArgumentException("La duración del " + tokenName + " debe ser positiva");
		}
	}
}
