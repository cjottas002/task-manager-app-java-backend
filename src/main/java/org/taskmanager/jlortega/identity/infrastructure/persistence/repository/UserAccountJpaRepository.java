package org.taskmanager.jlortega.identity.infrastructure.persistence.repository;

import org.taskmanager.jlortega.identity.infrastructure.persistence.entity.UserAccountEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserAccountJpaRepository extends JpaRepository<UserAccountEntity, UUID> {

	Optional<UserAccountEntity> findByUsername(String username);

	boolean existsByUsername(String username);
}
