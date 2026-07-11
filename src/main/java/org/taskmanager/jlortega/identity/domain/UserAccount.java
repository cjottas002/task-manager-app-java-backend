package org.taskmanager.jlortega.identity.domain;

import java.text.Normalizer;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public record UserAccount(
		UUID id,
		String username,
		String passwordHash,
		UserRole role,
		boolean enabled,
		Instant createdAt,
		Instant updatedAt,
		long version) {

	public static final int MAX_USERNAME_LENGTH = 100;
	public static final int MAX_PASSWORD_HASH_LENGTH = 255;

	public static UserAccount create(
			String username,
			String passwordHash,
			UserRole role,
			boolean enabled,
			Instant now) {
		return new UserAccount(null, username, passwordHash, role, enabled, now, now, 0);
	}

	public UserAccount {
		username = normalizeUsername(username);
		if (username.length() > MAX_USERNAME_LENGTH) {
			throw new IdentityValidationException("El nombre de usuario no puede superar los 100 caracteres");
		}

		if (passwordHash == null || passwordHash.isBlank()) {
			throw new IdentityValidationException("El hash de la contraseña es obligatorio");
		}
		if (passwordHash.length() > MAX_PASSWORD_HASH_LENGTH) {
			throw new IdentityValidationException("El hash de la contraseña no puede superar los 255 caracteres");
		}

		Objects.requireNonNull(role, "El rol es obligatorio");
		Objects.requireNonNull(createdAt, "La fecha de creación es obligatoria");
		Objects.requireNonNull(updatedAt, "La fecha de actualización es obligatoria");
		if (updatedAt.isBefore(createdAt)) {
			throw new IdentityValidationException("La fecha de actualización no puede ser anterior a la creación");
		}
		if (version < 0) {
			throw new IdentityValidationException("La versión no puede ser negativa");
		}
	}

	public static String normalizeUsername(String username) {
		if (username == null || username.isBlank()) {
			throw new IdentityValidationException("El nombre de usuario es obligatorio");
		}

		return Normalizer.normalize(username, Normalizer.Form.NFKC)
				.strip()
				.toLowerCase(Locale.ROOT);
	}

	public boolean isNew() {
		return id == null;
	}

	public UserAccount changePassword(String newPasswordHash, Instant changedAt) {
		return new UserAccount(id, username, newPasswordHash, role, enabled, createdAt, changedAt, version);
	}

	public UserAccount changeRole(UserRole newRole, Instant changedAt) {
		return new UserAccount(id, username, passwordHash, newRole, enabled, createdAt, changedAt, version);
	}

	public UserAccount changeEnabled(boolean newEnabled, Instant changedAt) {
		return new UserAccount(id, username, passwordHash, role, newEnabled, createdAt, changedAt, version);
	}
}
