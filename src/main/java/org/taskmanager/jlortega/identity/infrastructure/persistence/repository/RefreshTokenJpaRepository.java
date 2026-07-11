package org.taskmanager.jlortega.identity.infrastructure.persistence.repository;

import org.taskmanager.jlortega.identity.infrastructure.persistence.entity.RefreshTokenEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenJpaRepository extends JpaRepository<RefreshTokenEntity, UUID> {

	Optional<RefreshTokenEntity> findByTokenHash(String tokenHash);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT token FROM RefreshTokenEntity token WHERE token.tokenHash = :tokenHash")
	Optional<RefreshTokenEntity> findByTokenHashForUpdate(@Param("tokenHash") String tokenHash);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query("""
			UPDATE RefreshTokenEntity token
			SET token.revokedAt = :revokedAt
			WHERE token.user.id = :userId
			  AND token.revokedAt IS NULL
			  AND token.expiresAt > :revokedAt
			""")
	int revokeAllActiveByUserId(@Param("userId") UUID userId, @Param("revokedAt") Instant revokedAt);

	@Modifying(clearAutomatically = true, flushAutomatically = true)
	@Query(value = """
			DELETE FROM refresh_tokens
			WHERE id IN (
				SELECT id
				FROM refresh_tokens
				WHERE expires_at < :threshold
				ORDER BY expires_at
				LIMIT :batchSize
			)
			""", nativeQuery = true)
	int deleteExpiredBatchBefore(
			@Param("threshold") Instant threshold,
			@Param("batchSize") int batchSize);
}
