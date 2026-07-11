package org.taskmanager.jlortega.identity.application;

import java.time.Instant;

public record IssuedTokenPair(
		String accessToken,
		Instant accessTokenExpiresAt,
		String refreshToken,
		Instant refreshTokenExpiresAt) {
}
