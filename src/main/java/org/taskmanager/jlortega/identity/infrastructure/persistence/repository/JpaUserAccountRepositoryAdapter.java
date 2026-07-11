package org.taskmanager.jlortega.identity.infrastructure.persistence.repository;

import org.taskmanager.jlortega.identity.application.port.UserAccountRepository;
import org.taskmanager.jlortega.identity.domain.UserAccount;
import org.taskmanager.jlortega.identity.infrastructure.persistence.mapper.UserAccountEntityMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaUserAccountRepositoryAdapter implements UserAccountRepository {

	private final UserAccountJpaRepository repository;
	private final UserAccountEntityMapper mapper;

	public JpaUserAccountRepositoryAdapter(
			UserAccountJpaRepository repository,
			UserAccountEntityMapper mapper) {
		this.repository = repository;
		this.mapper = mapper;
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<UserAccount> findById(UUID id) {
		return repository.findById(id).map(mapper::toDomain);
	}

	@Override
	@Transactional(readOnly = true)
	public Optional<UserAccount> findByUsername(String username) {
		return repository.findByUsername(UserAccount.normalizeUsername(username)).map(mapper::toDomain);
	}

	@Override
	@Transactional(readOnly = true)
	public boolean existsByUsername(String username) {
		return repository.existsByUsername(UserAccount.normalizeUsername(username));
	}

	@Override
	@Transactional
	public UserAccount save(UserAccount account) {
		if (account.isNew()) {
			return mapper.toDomain(repository.saveAndFlush(mapper.toNewEntity(account)));
		}

		var entity = repository.findById(account.id())
				.orElseThrow(() -> new IllegalArgumentException("No existe la cuenta de usuario " + account.id()));
		entity.update(
				account.username(),
				account.passwordHash(),
				account.role(),
				account.enabled(),
				account.updatedAt());
		return mapper.toDomain(repository.saveAndFlush(entity));
	}
}
