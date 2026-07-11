package org.taskmanager.jlortega.identity.application;

import org.taskmanager.jlortega.identity.application.port.AccessTokenIssuer;
import org.taskmanager.jlortega.identity.application.port.RefreshTokenGenerator;
import org.taskmanager.jlortega.identity.application.port.RefreshTokenRepository;
import org.taskmanager.jlortega.identity.application.port.UserAccountRepository;
import org.taskmanager.jlortega.identity.domain.RefreshToken;
import org.taskmanager.jlortega.identity.domain.UserAccount;
import org.taskmanager.jlortega.identity.domain.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthenticationServiceTests {

	private static final Instant NOW = Instant.parse("2026-07-10T12:00:00Z");
	private static final UUID USER_ID = UUID.fromString("01980c1d-0a40-7000-8000-000000000101");
	private static final String OLD_HASH = "a".repeat(64);
	private static final String NEW_HASH = "b".repeat(64);

	private UserAccountRepository userRepository;
	private RefreshTokenRepository refreshTokenRepository;
	private AccessTokenIssuer accessTokenIssuer;
	private RefreshTokenGenerator refreshTokenGenerator;
	private AuthenticationService service;

	@BeforeEach
	void setUp() {
		userRepository = mock(UserAccountRepository.class);
		refreshTokenRepository = mock(RefreshTokenRepository.class);
		accessTokenIssuer = mock(AccessTokenIssuer.class);
		refreshTokenGenerator = mock(RefreshTokenGenerator.class);
		service = new AuthenticationService(
				userRepository,
				refreshTokenRepository,
				accessTokenIssuer,
				refreshTokenGenerator,
				Clock.fixed(NOW, ZoneOffset.UTC),
				new AuthenticationTokenPolicy(Duration.ofDays(30)));
	}

	@Test
	void shouldIssueAccessAndPersistOnlyRefreshHash() {
		// Arrange
		var user = enabledUser();
		when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
		when(accessTokenIssuer.issue(user)).thenReturn(new AccessToken("signed-jwt", NOW.plusSeconds(900)));
		when(refreshTokenGenerator.generate()).thenReturn(new GeneratedRefreshToken("raw-secret", NEW_HASH));
		when(refreshTokenRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

		// Act
		var result = service.issueForUser(USER_ID);

		// Assert
		assertThat(result.accessToken()).isEqualTo("signed-jwt");
		assertThat(result.refreshToken()).isEqualTo("raw-secret");
		var tokenCaptor = ArgumentCaptor.forClass(RefreshToken.class);
		verify(refreshTokenRepository).save(tokenCaptor.capture());
		assertThat(tokenCaptor.getValue().tokenHash()).isEqualTo(NEW_HASH);
		assertThat(tokenCaptor.getValue().tokenHash()).doesNotContain("raw-secret");
	}

	@Test
	void shouldRotateAnActiveRefreshToken() {
		// Arrange
		var user = enabledUser();
		var current = activeRefreshToken();
		when(refreshTokenGenerator.hash("old-secret")).thenReturn(OLD_HASH);
		when(refreshTokenRepository.findByTokenHashForUpdate(OLD_HASH)).thenReturn(Optional.of(current));
		when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
		when(accessTokenIssuer.issue(user)).thenReturn(new AccessToken("new-jwt", NOW.plusSeconds(900)));
		when(refreshTokenGenerator.generate()).thenReturn(new GeneratedRefreshToken("new-secret", NEW_HASH));
		when(refreshTokenRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

		// Act
		var result = service.refresh("old-secret");

		// Assert
		assertThat(result.refreshToken()).isEqualTo("new-secret");
		var tokenCaptor = ArgumentCaptor.forClass(RefreshToken.class);
		verify(refreshTokenRepository, org.mockito.Mockito.times(2)).save(tokenCaptor.capture());
		assertThat(tokenCaptor.getAllValues().getFirst().revokedAt()).isEqualTo(NOW);
		assertThat(tokenCaptor.getAllValues().get(1).tokenHash()).isEqualTo(NEW_HASH);
	}

	@Test
	void shouldRevokeAllActiveTokensWhenARevokedTokenIsReused() {
		// Arrange
		var revoked = new RefreshToken(
				UUID.randomUUID(),
				USER_ID,
				OLD_HASH,
				NOW.plus(Duration.ofDays(10)),
				NOW.minus(Duration.ofDays(10)),
				NOW.minus(Duration.ofDays(1)));
		when(refreshTokenGenerator.hash("reused-secret")).thenReturn(OLD_HASH);
		when(refreshTokenRepository.findByTokenHashForUpdate(OLD_HASH)).thenReturn(Optional.of(revoked));

		// Act y Assert
		assertThatThrownBy(() -> service.refresh("reused-secret"))
				.isInstanceOf(InvalidAuthenticationException.class);
		verify(refreshTokenRepository).revokeAllActiveByUserId(USER_ID, NOW);
		verify(accessTokenIssuer, never()).issue(any());
	}

	@Test
	void shouldRevokeAnExpiredRefreshToken() {
		// Arrange
		var expired = new RefreshToken(
				UUID.randomUUID(),
				USER_ID,
				OLD_HASH,
				NOW.minusSeconds(1),
				NOW.minus(Duration.ofDays(31)),
				null);
		when(refreshTokenGenerator.hash("expired-secret")).thenReturn(OLD_HASH);
		when(refreshTokenRepository.findByTokenHashForUpdate(OLD_HASH)).thenReturn(Optional.of(expired));
		when(refreshTokenRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

		// Act y Assert
		assertThatThrownBy(() -> service.refresh("expired-secret"))
				.isInstanceOf(InvalidAuthenticationException.class);
		var tokenCaptor = ArgumentCaptor.forClass(RefreshToken.class);
		verify(refreshTokenRepository).save(tokenCaptor.capture());
		assertThat(tokenCaptor.getValue().revokedAt()).isEqualTo(NOW);
		verify(refreshTokenRepository, never()).revokeAllActiveByUserId(any(), any());
	}

	@Test
	void shouldNotRevokeActiveTokensWhenARevokedExpiredTokenIsPresented() {
		// Arrange
		var expiredAndRevoked = new RefreshToken(
				UUID.randomUUID(),
				USER_ID,
				OLD_HASH,
				NOW.minusSeconds(1),
				NOW.minus(Duration.ofDays(31)),
				NOW.minus(Duration.ofDays(1)));
		when(refreshTokenGenerator.hash("old-revoked-secret")).thenReturn(OLD_HASH);
		when(refreshTokenRepository.findByTokenHashForUpdate(OLD_HASH)).thenReturn(Optional.of(expiredAndRevoked));
		when(refreshTokenRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

		// Act y Assert
		assertThatThrownBy(() -> service.refresh("old-revoked-secret"))
				.isInstanceOf(InvalidAuthenticationException.class);
		verify(refreshTokenRepository).save(expiredAndRevoked);
		verify(refreshTokenRepository, never()).revokeAllActiveByUserId(any(), any());
		verify(accessTokenIssuer, never()).issue(any());
	}

	@Test
	void shouldRejectAnUnknownRefreshTokenWithoutIssuingAccess() {
		// Arrange
		when(refreshTokenGenerator.hash("unknown-secret")).thenReturn(OLD_HASH);
		when(refreshTokenRepository.findByTokenHashForUpdate(OLD_HASH)).thenReturn(Optional.empty());

		// Act y Assert
		assertThatThrownBy(() -> service.refresh("unknown-secret"))
				.isInstanceOf(InvalidAuthenticationException.class);
		verify(accessTokenIssuer, never()).issue(any());
	}

	@Test
	void shouldRevokeAnActiveTokenOnLogout() {
		// Arrange
		var current = activeRefreshToken();
		when(refreshTokenGenerator.hash("active-secret")).thenReturn(OLD_HASH);
		when(refreshTokenRepository.findByTokenHashForUpdate(OLD_HASH)).thenReturn(Optional.of(current));
		when(refreshTokenRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

		// Act
		service.logout("active-secret");

		// Assert
		var tokenCaptor = ArgumentCaptor.forClass(RefreshToken.class);
		verify(refreshTokenRepository).save(tokenCaptor.capture());
		assertThat(tokenCaptor.getValue().revokedAt()).isEqualTo(NOW);
	}

	private UserAccount enabledUser() {
		return new UserAccount(
				USER_ID,
				"learner",
				"{noop}secret",
				UserRole.USER,
				true,
				NOW.minus(Duration.ofDays(1)),
				NOW.minus(Duration.ofDays(1)),
				0);
	}

	private RefreshToken activeRefreshToken() {
		return new RefreshToken(
				UUID.randomUUID(),
				USER_ID,
				OLD_HASH,
				NOW.plus(Duration.ofDays(10)),
				NOW.minus(Duration.ofDays(1)),
				null);
	}
}
