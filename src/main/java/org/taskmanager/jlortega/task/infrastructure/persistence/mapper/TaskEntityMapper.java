package org.taskmanager.jlortega.task.infrastructure.persistence.mapper;

import org.taskmanager.jlortega.task.domain.Task;
import org.taskmanager.jlortega.task.infrastructure.persistence.entity.TaskEntity;
import org.springframework.stereotype.Component;

@Component
public final class TaskEntityMapper {

	public Task toDomain(TaskEntity entity) {
		return new Task(
				entity.getId(),
				entity.getOwnerId(),
				entity.getTitle(),
				entity.getDescription(),
				entity.getStatus(),
				entity.getCreatedAt(),
				entity.getVersion());
	}

	public TaskEntity toNewEntity(Task task) {
		if (!task.isNew()) {
			throw new IllegalArgumentException("La tarea ya está persistida");
		}

		return new TaskEntity(
				task.ownerId(),
				task.title(),
				task.description(),
				task.status(),
				task.createdAt());
	}
}
