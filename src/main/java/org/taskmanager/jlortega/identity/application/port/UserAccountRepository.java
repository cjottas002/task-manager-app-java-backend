package org.taskmanager.jlortega.identity.application.port;

import org.taskmanager.jlortega.identity.domain.UserAccount;

import java.util.Optional;
import java.util.UUID;

public interface UserAccountRepository {

	Optional<UserAccount> findById(UUID id);

	Optional<UserAccount> findByUsername(String username);

	boolean existsByUsername(String username);

	UserAccount save(UserAccount account);
}
