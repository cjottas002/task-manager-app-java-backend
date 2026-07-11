package org.taskmanager.jlortega.task.application;

import org.taskmanager.jlortega.task.domain.Task;
import org.taskmanager.jlortega.task.domain.TaskStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TaskService {

	List<Task> findAll(UUID ownerId);

	TaskPage findPage(UUID ownerId, int page, int size);

	TaskPage findPage(UUID ownerId, TaskStatus status, int page, int size);

	Optional<Task> findById(UUID ownerId, UUID id);

	Task create(UUID ownerId, String title, String description);

	Task update(UUID ownerId, UUID id, long expectedVersion, String title, String description);

	Task replace(UUID ownerId, UUID id, long expectedVersion, String title, String description, TaskStatus status);

	Task setStatus(UUID ownerId, UUID id, long expectedVersion, TaskStatus status);

	void delete(UUID ownerId, UUID id, long expectedVersion);
}
