package org.taskmanager.jlortega.identity.infrastructure.persistence;

import org.taskmanager.jlortega.identity.application.port.RefreshTokenRepository;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RefreshTokenCleanupJobTests {

	@Test
	void shouldDeleteTokensExpiredBeforeTheRetentionWindow() {
		// Arrange
		var now = Instant.parse("2026-07-10T12:00:00Z");
		var repository = mock(RefreshTokenRepository.class);
		var threshold = now.minus(Duration.ofDays(7));
		when(repository.deleteExpiredBatchBefore(threshold, 500)).thenReturn(500, 4);
		var job = new RefreshTokenCleanupJob(
				repository,
				Clock.fixed(now, ZoneOffset.UTC),
				Duration.ofDays(7),
				500,
				20);

		// Act
		var deleted = job.deleteExpiredTokens();

		// Assert
		assertThat(deleted).isEqualTo(504);
		verify(repository, org.mockito.Mockito.times(2)).deleteExpiredBatchBefore(threshold, 500);
	}

	@Test
	void shouldRejectANegativeRetention() {
		// Arrange
		var repository = mock(RefreshTokenRepository.class);
		var clock = Clock.fixed(Instant.parse("2026-07-10T12:00:00Z"), ZoneOffset.UTC);

		// Act y Assert
		assertThatThrownBy(() -> new RefreshTokenCleanupJob(
				repository,
				clock,
				Duration.ofSeconds(-1),
				500,
				20))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("no puede ser negativa");
	}
}
