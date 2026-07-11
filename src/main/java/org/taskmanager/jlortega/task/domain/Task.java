package org.taskmanager.jlortega.task.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record Task(
		UUID id,
		UUID ownerId,
		String title,
		String description,
		TaskStatus status,
		Instant createdAt,
		long version) {

	public static final int MAX_TITLE_LENGTH = 150;
	public static final int MAX_DESCRIPTION_LENGTH = 2_000;

	public static Task create(UUID ownerId, String title, String description, Instant createdAt) {
		return new Task(null, ownerId, title, description, TaskStatus.PENDING, createdAt, 0);
	}

	public Task {
		Objects.requireNonNull(ownerId, "El propietario es obligatorio");
		if (title == null || title.isBlank()) {
			throw new TaskValidationException("El título es obligatorio");
		}

		title = title.strip();
		description = description == null ? "" : description.strip();
		if (title.length() > MAX_TITLE_LENGTH) {
			throw new TaskValidationException("El título no puede superar los 150 caracteres");
		}
		if (description.length() > MAX_DESCRIPTION_LENGTH) {
			throw new TaskValidationException("La descripción no puede superar los 2.000 caracteres");
		}
		Objects.requireNonNull(status, "El estado es obligatorio");
		Objects.requireNonNull(createdAt, "La fecha de creación es obligatoria");
		if (version < 0) {
			throw new TaskValidationException("La versión no puede ser negativa");
		}
	}

	public boolean isNew() {
		return id == null;
	}

	public Task updateDetails(String title, String description) {
		return new Task(id, ownerId, title, description, status, createdAt, version);
	}

	public Task withStatus(TaskStatus newStatus) {
		return new Task(id, ownerId, title, description, newStatus, createdAt, version);
	}
}
