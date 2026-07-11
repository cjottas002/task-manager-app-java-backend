package org.taskmanager.jlortega.identity.infrastructure.persistence.repository;

import org.taskmanager.jlortega.identity.application.port.RefreshTokenRepository;
import org.taskmanager.jlortega.identity.domain.RefreshToken;
import org.taskmanager.jlortega.identity.infrastructure.persistence.mapper.RefreshTokenEntityMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaRefreshTokenRepositoryAdapter implements RefreshTokenRepository {

	private final RefreshTokenJpaRepository repository;
	private final UserAccountJpaRepository userRepository;
	private final RefreshTokenEntityMapper mapper;

	public JpaRefreshTokenRepositoryAdapter(
			RefreshTokenJpaRepository repository,
			UserAccountJpaRepository userRepository,
			RefreshTokenEntityMapper mapper) {
		this.repository = repository;
		this.userRepository = userRepository;
		this.mapper = mapper;
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<RefreshToken> findByTokenHash(String tokenHash) {
		return repository.findByTokenHash(tokenHash).map(mapper::toDomain);
	}

	@Override
	@Transactional
	public Optional<RefreshToken> findByTokenHashForUpdate(String tokenHash) {
		return repository.findByTokenHashForUpdate(tokenHash).map(mapper::toDomain);
	}

	@Override
	@Transactional
	public RefreshToken save(RefreshToken refreshToken) {
		if (refreshToken.isNew()) {
			var user = userRepository.getReferenceById(refreshToken.userId());
			return mapper.toDomain(repository.saveAndFlush(mapper.toNewEntity(refreshToken, user)));
		}

		var entity = repository.findById(refreshToken.id())
				.orElseThrow(() -> new IllegalArgumentException("No existe el refresh token " + refreshToken.id()));
		if (refreshToken.revokedAt() != null) {
			entity.revoke(refreshToken.revokedAt());
		}
		return mapper.toDomain(repository.saveAndFlush(entity));
	}

	@Override
	@Transactional
	public int revokeAllActiveByUserId(UUID userId, Instant revokedAt) {
		return repository.revokeAllActiveByUserId(userId, revokedAt);
	}

	@Override
	@Transactional
	public int deleteExpiredBatchBefore(Instant threshold, int batchSize) {
		return repository.deleteExpiredBatchBefore(threshold, batchSize);
	}
}
