package org.taskmanager.jlortega.identity.presentation.api.v1.mapper;

import org.taskmanager.jlortega.identity.application.IssuedTokenPair;
import org.taskmanager.jlortega.identity.domain.UserAccount;
import org.taskmanager.jlortega.identity.presentation.api.v1.dto.CurrentUserResponse;
import org.taskmanager.jlortega.identity.presentation.api.v1.dto.TokenResponse;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Component
public final class IdentityApiMapper {

	private static final String BEARER_TOKEN_TYPE = "Bearer";

	private final Clock clock;

	public IdentityApiMapper(Clock clock) {
		this.clock = clock;
	}

	public TokenResponse toTokenResponse(IssuedTokenPair tokenPair) {
		var expiresIn = remainingSeconds(Instant.now(clock), tokenPair.accessTokenExpiresAt());
		return new TokenResponse(
				tokenPair.accessToken(),
				tokenPair.refreshToken(),
				BEARER_TOKEN_TYPE,
				expiresIn,
				tokenPair.accessTokenExpiresAt(),
				tokenPair.refreshTokenExpiresAt());
	}

	public CurrentUserResponse toCurrentUserResponse(UserAccount user) {
		return new CurrentUserResponse(user.id(), user.username(), user.role().name());
	}

	private static long remainingSeconds(Instant now, Instant expiresAt) {
		return Math.max(0, Duration.between(now, expiresAt).toSeconds());
	}
}
