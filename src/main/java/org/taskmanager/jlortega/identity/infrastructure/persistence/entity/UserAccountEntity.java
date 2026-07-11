package org.taskmanager.jlortega.identity.infrastructure.persistence.entity;

import org.taskmanager.jlortega.identity.domain.UserAccount;
import org.taskmanager.jlortega.identity.domain.UserRole;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "app_users")
public class UserAccountEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(nullable = false, length = UserAccount.MAX_USERNAME_LENGTH)
	private String username;

	@Column(name = "password_hash", nullable = false, length = UserAccount.MAX_PASSWORD_HASH_LENGTH)
	private String passwordHash;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 16)
	private UserRole role;

	@Column(nullable = false)
	private boolean enabled;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@Version
	@Column(nullable = false)
	private long version;

	protected UserAccountEntity() {
		// Constructor requerido por JPA.
	}

	public UserAccountEntity(
			String username,
			String passwordHash,
			UserRole role,
			boolean enabled,
			Instant createdAt,
			Instant updatedAt) {
		update(username, passwordHash, role, enabled, updatedAt);
		this.createdAt = createdAt;
	}

	@PrePersist
	void assignTimestamps() {
		var now = Instant.now();
		if (createdAt == null) {
			createdAt = now;
		}
		if (updatedAt == null) {
			updatedAt = createdAt;
		}
	}

	public void update(
			String username,
			String passwordHash,
			UserRole role,
			boolean enabled,
			Instant updatedAt) {
		this.username = UserAccount.normalizeUsername(username);
		if (passwordHash == null || passwordHash.isBlank()) {
			throw new IllegalArgumentException("El hash de la contraseña es obligatorio");
		}
		this.passwordHash = passwordHash;
		this.role = Objects.requireNonNull(role, "El rol es obligatorio");
		this.enabled = enabled;
		this.updatedAt = Objects.requireNonNull(updatedAt, "La fecha de actualización es obligatoria");
	}

	public UUID getId() {
		return id;
	}

	public String getUsername() {
		return username;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public UserRole getRole() {
		return role;
	}

	public boolean isEnabled() {
		return enabled;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

	public long getVersion() {
		return version;
	}
}
