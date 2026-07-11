package org.taskmanager.jlortega.identity.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

public record RefreshToken(
		UUID id,
		UUID userId,
		String tokenHash,
		Instant expiresAt,
		Instant createdAt,
		Instant revokedAt) {

	private static final Pattern SHA_256_PATTERN = Pattern.compile("[0-9a-f]{64}");

	public static RefreshToken issue(UUID userId, String tokenHash, Instant expiresAt, Instant createdAt) {
		return new RefreshToken(null, userId, tokenHash, expiresAt, createdAt, null);
	}

	public RefreshToken {
		Objects.requireNonNull(userId, "El usuario es obligatorio");
		if (tokenHash == null || !SHA_256_PATTERN.matcher(tokenHash).matches()) {
			throw new IdentityValidationException("El refresh token debe almacenarse como hash SHA-256 hexadecimal");
		}
		Objects.requireNonNull(expiresAt, "La fecha de expiración es obligatoria");
		Objects.requireNonNull(createdAt, "La fecha de creación es obligatoria");
		if (!expiresAt.isAfter(createdAt)) {
			throw new IdentityValidationException("La expiración debe ser posterior a la creación");
		}
		if (revokedAt != null && revokedAt.isBefore(createdAt)) {
			throw new IdentityValidationException("La revocación no puede ser anterior a la creación");
		}
	}

	public boolean isNew() {
		return id == null;
	}

	public boolean isRevoked() {
		return revokedAt != null;
	}

	public boolean isExpired(Instant now) {
		return !expiresAt.isAfter(Objects.requireNonNull(now, "La fecha actual es obligatoria"));
	}

	public boolean isActive(Instant now) {
		return !isRevoked() && !isExpired(now);
	}

	public RefreshToken revoke(Instant revokedAt) {
		Objects.requireNonNull(revokedAt, "La fecha de revocación es obligatoria");
		if (isRevoked()) {
			return this;
		}
		return new RefreshToken(id, userId, tokenHash, expiresAt, createdAt, revokedAt);
	}
}
