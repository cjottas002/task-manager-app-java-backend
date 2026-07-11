package org.taskmanager.jlortega.identity.application;

import java.time.Duration;
import java.util.Objects;

public record AuthenticationTokenPolicy(Duration refreshTokenTtl) {

	public AuthenticationTokenPolicy {
		Objects.requireNonNull(refreshTokenTtl, "La duración del refresh token es obligatoria");
		if (refreshTokenTtl.isNegative() || refreshTokenTtl.isZero()) {
			throw new IllegalArgumentException("La duración del refresh token debe ser positiva");
		}
	}
}
