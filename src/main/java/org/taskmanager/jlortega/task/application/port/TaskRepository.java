package org.taskmanager.jlortega.task.application.port;

import org.taskmanager.jlortega.task.application.TaskPage;
import org.taskmanager.jlortega.task.domain.Task;
import org.taskmanager.jlortega.task.domain.TaskStatus;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TaskRepository {

	List<Task> findAll(UUID ownerId);

	TaskPage findPage(UUID ownerId, int page, int size);

	TaskPage findPage(UUID ownerId, TaskStatus status, int page, int size);

	Optional<Task> findById(UUID ownerId, UUID id);

	Task create(Task task);

	Optional<Task> update(Task task);

	boolean deleteById(UUID ownerId, UUID id);
}
