package org.taskmanager.jlortega.identity.infrastructure.persistence.repository;

import org.taskmanager.jlortega.identity.application.port.RefreshTokenRepository;
import org.taskmanager.jlortega.identity.application.port.UserAccountRepository;
import org.taskmanager.jlortega.identity.domain.RefreshToken;
import org.taskmanager.jlortega.identity.domain.UserAccount;
import org.taskmanager.jlortega.identity.domain.UserRole;
import org.taskmanager.jlortega.identity.infrastructure.persistence.mapper.RefreshTokenEntityMapper;
import org.taskmanager.jlortega.identity.infrastructure.persistence.mapper.UserAccountEntityMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
@Import({
		JpaUserAccountRepositoryAdapter.class,
		JpaRefreshTokenRepositoryAdapter.class,
		UserAccountEntityMapper.class,
		RefreshTokenEntityMapper.class
})
class IdentityPersistenceAdapterTests {

	private final UserAccountRepository userRepository;
	private final RefreshTokenRepository refreshTokenRepository;

	@Autowired
	IdentityPersistenceAdapterTests(
			UserAccountRepository userRepository,
			RefreshTokenRepository refreshTokenRepository) {
		this.userRepository = userRepository;
		this.refreshTokenRepository = refreshTokenRepository;
	}

	@Test
	void shouldLoadDisabledReservedDemoAccountFromMigration() {
		// Arrange / Act
		var result = userRepository.findByUsername("DEMO");

		// Assert
		assertThat(result).isPresent();
		assertThat(result.orElseThrow().id().toString())
				.isEqualTo("00000000-0000-0000-0000-000000000001");
		assertThat(result.orElseThrow().enabled()).isFalse();
		assertThat(result.orElseThrow().passwordHash()).isEqualTo("!");
	}

	@Test
	void shouldPersistAndFindUserByNormalizedUsername() {
		// Arrange
		var now = Instant.parse("2026-07-10T12:00:00Z");
		var account = UserAccount.create(
				"  Alice  ",
				"{bcrypt}password-hash",
				UserRole.USER,
				true,
				now);

		// Act
		var saved = userRepository.save(account);
		var result = userRepository.findByUsername("ALICE");

		// Assert
		assertThat(saved.id()).isNotNull();
		assertThat(result).contains(saved);
		assertThat(userRepository.existsByUsername(" Alice ")).isTrue();
	}

	@Test
	void shouldPersistAndRevokeHashedRefreshToken() {
		// Arrange
		var createdAt = Instant.parse("2026-07-10T12:00:00Z");
		var account = userRepository.save(UserAccount.create(
				"bob",
				"{bcrypt}password-hash",
				UserRole.USER,
				true,
				createdAt));
		var tokenHash = "b".repeat(64);
		var token = RefreshToken.issue(
				account.id(),
				tokenHash,
				createdAt.plusSeconds(3_600),
				createdAt);

		// Act
		var saved = refreshTokenRepository.save(token);
		var revokedCount = refreshTokenRepository.revokeAllActiveByUserId(
				account.id(),
				createdAt.plusSeconds(60));
		var result = refreshTokenRepository.findByTokenHashForUpdate(tokenHash);

		// Assert
		assertThat(saved.id()).isNotNull();
		assertThat(saved.tokenHash()).isEqualTo(tokenHash);
		assertThat(revokedCount).isOne();
		assertThat(result).isPresent();
		assertThat(result.orElseThrow().isRevoked()).isTrue();
	}
}
