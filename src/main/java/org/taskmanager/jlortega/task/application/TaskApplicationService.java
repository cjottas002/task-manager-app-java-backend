package org.taskmanager.jlortega.task.application;

import org.taskmanager.jlortega.task.application.port.TaskRepository;
import org.taskmanager.jlortega.task.domain.Task;
import org.taskmanager.jlortega.task.domain.TaskStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class TaskApplicationService implements TaskService {

	private final TaskRepository repository;
	private final Clock clock;

	public TaskApplicationService(TaskRepository repository, Clock clock) {
		this.repository = repository;
		this.clock = clock;
	}

	@Override
	public List<Task> findAll(UUID ownerId) {
		return repository.findAll(ownerId);
	}

	@Override
	public TaskPage findPage(UUID ownerId, int page, int size) {
		validatePagination(page, size);
		return repository.findPage(ownerId, page, size);
	}

	@Override
	public TaskPage findPage(UUID ownerId, TaskStatus status, int page, int size) {
		validatePagination(page, size);
		return repository.findPage(ownerId, status, page, size);
	}

	private void validatePagination(int page, int size) {
		if (page < 0) {
			throw new InvalidTaskQueryException("La página no puede ser negativa");
		}
		if (size < 1 || size > 100) {
			throw new InvalidTaskQueryException("El tamaño de página debe estar entre 1 y 100");
		}
	}

	@Override
	public Optional<Task> findById(UUID ownerId, UUID id) {
		return repository.findById(ownerId, id);
	}

	@Override
	@Transactional
	public Task create(UUID ownerId, String title, String description) {
		var task = Task.create(ownerId, title, description, Instant.now(clock));
		return repository.create(task);
	}

	@Override
	@Transactional
	public Task update(UUID ownerId, UUID id, long expectedVersion, String title, String description) {
		var currentTask = findRequired(ownerId, id);
		if (currentTask.version() != expectedVersion) {
			throw new TaskConflictException(id);
		}
		var task = currentTask.updateDetails(title, description);
		return repository.update(task).orElseThrow(() -> new TaskNotFoundException(id));
	}

	@Override
	@Transactional
	public Task replace(UUID ownerId, UUID id, long expectedVersion, String title, String description, TaskStatus status) {
		var currentTask = findRequired(ownerId, id);
		if (currentTask.version() != expectedVersion) {
			throw new TaskConflictException(id);
		}
		var task = currentTask.updateDetails(title, description).withStatus(status);
		return repository.update(task).orElseThrow(() -> new TaskNotFoundException(id));
	}

	@Override
	@Transactional
	public Task setStatus(UUID ownerId, UUID id, long expectedVersion, TaskStatus status) {
		var currentTask = findRequired(ownerId, id);
		if (currentTask.version() != expectedVersion) {
			throw new TaskConflictException(id);
		}
		var task = currentTask.withStatus(status);
		return repository.update(task).orElseThrow(() -> new TaskNotFoundException(id));
	}

	@Override
	@Transactional
	public void delete(UUID ownerId, UUID id, long expectedVersion) {
		var currentTask = findRequired(ownerId, id);
		if (currentTask.version() != expectedVersion) {
			throw new TaskConflictException(id);
		}
		if (!repository.deleteById(ownerId, id)) {
			throw new TaskNotFoundException(id);
		}
	}

	private Task findRequired(UUID ownerId, UUID id) {
		return repository.findById(ownerId, id).orElseThrow(() -> new TaskNotFoundException(id));
	}
}
