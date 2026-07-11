package org.taskmanager.jlortega.identity.infrastructure.persistence.mapper;

import org.taskmanager.jlortega.identity.domain.RefreshToken;
import org.taskmanager.jlortega.identity.infrastructure.persistence.entity.RefreshTokenEntity;
import org.taskmanager.jlortega.identity.infrastructure.persistence.entity.UserAccountEntity;
import org.springframework.stereotype.Component;

@Component
public class RefreshTokenEntityMapper {

	public RefreshToken toDomain(RefreshTokenEntity entity) {
		return new RefreshToken(
				entity.getId(),
				entity.getUser().getId(),
				entity.getTokenHash(),
				entity.getExpiresAt(),
				entity.getCreatedAt(),
				entity.getRevokedAt());
	}

	public RefreshTokenEntity toNewEntity(RefreshToken token, UserAccountEntity user) {
		if (!token.isNew()) {
			throw new IllegalArgumentException("Sólo se puede crear una entidad nueva desde un token sin id");
		}

		return new RefreshTokenEntity(
				user,
				token.tokenHash(),
				token.expiresAt(),
				token.createdAt(),
				token.revokedAt());
	}
}
