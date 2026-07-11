package org.taskmanager.jlortega.identity.application.port;

import org.taskmanager.jlortega.identity.domain.RefreshToken;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository {

	Optional<RefreshToken> findByTokenHash(String tokenHash);

	Optional<RefreshToken> findByTokenHashForUpdate(String tokenHash);

	RefreshToken save(RefreshToken refreshToken);

	int revokeAllActiveByUserId(UUID userId, Instant revokedAt);

	int deleteExpiredBatchBefore(Instant threshold, int batchSize);
}
