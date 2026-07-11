package org.taskmanager.jlortega.task.infrastructure.persistence.entity;

import org.taskmanager.jlortega.task.domain.TaskStatus;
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
@Table(name = "tasks")
public class TaskEntity {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(name = "owner_id", nullable = false, updatable = false)
	private UUID ownerId;

	@Column(nullable = false, length = 150)
	private String title;

	@Column(nullable = false, length = 2_000)
	private String description;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 32)
	private TaskStatus status;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Version
	@Column(nullable = false)
	private long version;

	protected TaskEntity() {
		// Constructor requerido por JPA.
	}

	public TaskEntity(UUID ownerId, String title, String description) {
		this(ownerId, title, description, TaskStatus.PENDING, null);
	}

	public TaskEntity(
			UUID ownerId,
			String title,
			String description,
			TaskStatus status,
			Instant createdAt) {
		this.ownerId = Objects.requireNonNull(ownerId, "El propietario es obligatorio");
		setTitle(title);
		this.description = description == null ? "" : description.strip();
		this.status = Objects.requireNonNull(status, "El estado es obligatorio");
		this.createdAt = createdAt;
	}

	@PrePersist
	void assignCreationDate() {
		if (createdAt == null) {
			createdAt = Instant.now();
		}
	}

	public void markCompleted() {
		status = TaskStatus.COMPLETED;
	}

	public void update(String title, String description, TaskStatus status) {
		setTitle(title);
		this.description = description == null ? "" : description.strip();
		this.status = Objects.requireNonNull(status, "El estado es obligatorio");
	}

	private void setTitle(String title) {
		if (title == null || title.isBlank()) {
			throw new IllegalArgumentException("El título es obligatorio");
		}
		this.title = title.strip();
	}

	public UUID getId() {
		return id;
	}

	public UUID getOwnerId() {
		return ownerId;
	}

	public String getTitle() {
		return title;
	}

	public String getDescription() {
		return description;
	}

	public TaskStatus getStatus() {
		return status;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public long getVersion() {
		return version;
	}
}
