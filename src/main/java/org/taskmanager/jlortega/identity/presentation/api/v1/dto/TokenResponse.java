package org.taskmanager.jlortega.identity.presentation.api.v1.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;

@Schema(description = "Access token JWT y refresh token opaco")
public record TokenResponse(
		String accessToken,
		String refreshToken,
		@Schema(example = "Bearer") String tokenType,
		@Schema(description = "Segundos restantes de validez del access token") long expiresIn,
		Instant accessTokenExpiresAt,
		Instant refreshTokenExpiresAt) {
}
