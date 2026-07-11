package org.taskmanager.jlortega.identity.infrastructure.persistence.mapper;

import org.taskmanager.jlortega.identity.domain.UserAccount;
import org.taskmanager.jlortega.identity.infrastructure.persistence.entity.UserAccountEntity;
import org.springframework.stereotype.Component;

@Component
public class UserAccountEntityMapper {

	public UserAccount toDomain(UserAccountEntity entity) {
		return new UserAccount(
				entity.getId(),
				entity.getUsername(),
				entity.getPasswordHash(),
				entity.getRole(),
				entity.isEnabled(),
				entity.getCreatedAt(),
				entity.getUpdatedAt(),
				entity.getVersion());
	}

	public UserAccountEntity toNewEntity(UserAccount account) {
		if (!account.isNew()) {
			throw new IllegalArgumentException("Sólo se puede crear una entidad nueva desde una cuenta sin id");
		}

		return new UserAccountEntity(
				account.username(),
				account.passwordHash(),
				account.role(),
				account.enabled(),
				account.createdAt(),
				account.updatedAt());
	}
}
