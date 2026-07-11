package org.taskmanager.jlortega.identity.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "refresh_tokens")
public class RefreshTokenEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "user_id", nullable = false, updatable = false)
	private UserAccountEntity user;

	@Column(name = "token_hash", nullable = false, length = 64, updatable = false)
	private String tokenHash;

	@Column(name = "expires_at", nullable = false, updatable = false)
	private Instant expiresAt;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "revoked_at")
	private Instant revokedAt;

	protected RefreshTokenEntity() {
		// Constructor requerido por JPA.
	}

	public RefreshTokenEntity(
			UserAccountEntity user,
			String tokenHash,
			Instant expiresAt,
			Instant createdAt,
			Instant revokedAt) {
		this.user = Objects.requireNonNull(user, "El usuario es obligatorio");
		this.tokenHash = Objects.requireNonNull(tokenHash, "El hash del token es obligatorio");
		this.expiresAt = Objects.requireNonNull(expiresAt, "La fecha de expiración es obligatoria");
		this.createdAt = createdAt;
		this.revokedAt = revokedAt;
	}

	@PrePersist
	void assignCreationDate() {
		if (createdAt == null) {
			createdAt = Instant.now();
		}
	}

	public void revoke(Instant revokedAt) {
		if (this.revokedAt == null) {
			this.revokedAt = Objects.requireNonNull(revokedAt, "La fecha de revocación es obligatoria");
		}
	}

	public UUID getId() {
		return id;
	}

	public UserAccountEntity getUser() {
		return user;
	}

	public String getTokenHash() {
		return tokenHash;
	}

	public Instant getExpiresAt() {
		return expiresAt;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getRevokedAt() {
		return revokedAt;
	}
}
