package org.taskmanager.jlortega.identity.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IdentityDomainTests {

	@Test
	void shouldNormalizeUsernameWhenCreatingAccount() {
		// Arrange
		var now = Instant.parse("2026-07-10T12:00:00Z");

		// Act
		var account = UserAccount.create("  Alice  ", "{bcrypt}password-hash", UserRole.USER, true, now);

		// Assert
		assertThat(account.username()).isEqualTo("alice");
		assertThat(account.createdAt()).isEqualTo(now);
		assertThat(account.updatedAt()).isEqualTo(now);
	}

	@Test
	void shouldRejectRawRefreshToken() {
		// Arrange
		var now = Instant.parse("2026-07-10T12:00:00Z");

		// Act / Assert
		assertThatThrownBy(() -> RefreshToken.issue(
				UUID.randomUUID(),
				"token-en-claro",
				now.plusSeconds(3_600),
				now))
				.isInstanceOf(IdentityValidationException.class)
				.hasMessageContaining("SHA-256");
	}

	@Test
	void shouldRevokeRefreshTokenImmutably() {
		// Arrange
		var createdAt = Instant.parse("2026-07-10T12:00:00Z");
		var revokedAt = createdAt.plusSeconds(60);
		var token = RefreshToken.issue(
				UUID.randomUUID(),
				"a".repeat(64),
				createdAt.plusSeconds(3_600),
				createdAt);

		// Act
		var revokedToken = token.revoke(revokedAt);

		// Assert
		assertThat(token.isRevoked()).isFalse();
		assertThat(revokedToken.isRevoked()).isTrue();
		assertThat(revokedToken.revokedAt()).isEqualTo(revokedAt);
	}
}
