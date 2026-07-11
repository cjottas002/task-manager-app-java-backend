package org.taskmanager.jlortega.task.infrastructure.persistence.repository;

import org.taskmanager.jlortega.task.application.port.TaskRepository;
import org.taskmanager.jlortega.task.application.TaskPage;
import org.taskmanager.jlortega.task.domain.Task;
import org.taskmanager.jlortega.task.domain.TaskStatus;
import org.taskmanager.jlortega.task.infrastructure.persistence.mapper.TaskEntityMapper;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaTaskRepositoryAdapter implements TaskRepository {

	private final TaskJpaRepository repository;
	private final TaskEntityMapper mapper;

	public JpaTaskRepositoryAdapter(TaskJpaRepository repository, TaskEntityMapper mapper) {
		this.repository = repository;
		this.mapper = mapper;
	}

	@Override
	public List<Task> findAll(UUID ownerId) {
		return repository.findAllByOwnerIdOrderByCreatedAtDesc(ownerId)
				.stream()
				.map(mapper::toDomain)
				.toList();
	}

	@Override
	public TaskPage findPage(UUID ownerId, Optional<TaskStatus> status, int page, int size) {
		var sort = Sort.by(
				Sort.Order.desc("createdAt"),
				Sort.Order.desc("id"));
		var pageable = PageRequest.of(page, size, sort);
		var entities = status
				.map(value -> repository.findAllByOwnerIdAndStatus(ownerId, value, pageable))
				.orElseGet(() -> repository.findAllByOwnerId(ownerId, pageable));
		var tasks = entities.getContent().stream().map(mapper::toDomain).toList();
		return new TaskPage(tasks, entities.getTotalElements(), entities.getTotalPages(), page, size);
	}

	@Override
	public Optional<Task> findById(UUID ownerId, UUID id) {
		return repository.findByOwnerIdAndId(ownerId, id).map(mapper::toDomain);
	}

	@Override
	public Task create(Task task) {
		var entity = mapper.toNewEntity(task);
		var savedEntity = repository.saveAndFlush(entity);
		return mapper.toDomain(savedEntity);
	}

	@Override
	public Optional<Task> update(Task task) {
		return repository.findByOwnerIdAndId(task.ownerId(), task.id())
				.map(entity -> {
						entity.update(task.title(), task.description(), task.status());
						return mapper.toDomain(repository.saveAndFlush(entity));
				});
	}

	@Override
	public boolean deleteById(UUID ownerId, UUID id) {
		var entity = repository.findByOwnerIdAndId(ownerId, id);
		if (entity.isEmpty()) {
			return false;
		}

		repository.delete(entity.orElseThrow());
		repository.flush();
		return true;
	}
}
