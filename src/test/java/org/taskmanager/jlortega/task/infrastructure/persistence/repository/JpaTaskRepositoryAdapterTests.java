package org.taskmanager.jlortega.task.infrastructure.persistence.repository;

import org.taskmanager.jlortega.identity.domain.UserRole;
import org.taskmanager.jlortega.identity.infrastructure.persistence.entity.UserAccountEntity;
import org.taskmanager.jlortega.identity.infrastructure.persistence.repository.UserAccountJpaRepository;
import org.taskmanager.jlortega.task.application.port.TaskRepository;
import org.taskmanager.jlortega.task.domain.Task;
import org.taskmanager.jlortega.task.domain.TaskStatus;
import org.taskmanager.jlortega.task.infrastructure.persistence.mapper.TaskEntityMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
@Import({JpaTaskRepositoryAdapter.class, TaskEntityMapper.class})
class JpaTaskRepositoryAdapterTests {

	private static final UUID OWNER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

	private final TaskRepository repository;
	private final UserAccountJpaRepository userRepository;

	@Autowired
	JpaTaskRepositoryAdapterTests(
			TaskRepository repository,
			UserAccountJpaRepository userRepository) {
		this.repository = repository;
		this.userRepository = userRepository;
	}

	@Test
	void shouldCreateAndMapTask() {
		// Arrange
		var createdAt = Instant.parse("2026-07-10T12:00:00Z");
		var task = Task.create(OWNER_ID, "Persistir una tarea", "Usar el adaptador JPA", createdAt);

		// Act
		var result = repository.create(task);

		// Assert
		assertThat(result.id()).isNotNull();
		assertThat(result.ownerId()).isEqualTo(OWNER_ID);
		assertThat(result.title()).isEqualTo("Persistir una tarea");
		assertThat(result.description()).isEqualTo("Usar el adaptador JPA");
		assertThat(result.status()).isEqualTo(TaskStatus.PENDING);
		assertThat(result.createdAt()).isEqualTo(createdAt);
	}

	@Test
	void shouldUpdateTask() {
		// Arrange
		var createdAt = Instant.parse("2026-07-10T12:00:00Z");
		var persistedTask = repository.create(Task.create(OWNER_ID, "Título original", "", createdAt));
		var updatedTask = persistedTask.updateDetails("Título actualizado", "Nueva descripción")
				.withStatus(TaskStatus.COMPLETED);

		// Act
		var result = repository.update(updatedTask);

		// Assert
		assertThat(result).isPresent();
		assertThat(result.orElseThrow().title()).isEqualTo("Título actualizado");
		assertThat(result.orElseThrow().description()).isEqualTo("Nueva descripción");
		assertThat(result.orElseThrow().status()).isEqualTo(TaskStatus.COMPLETED);
	}

	@Test
	void shouldDeleteTask() {
		// Arrange
		var createdAt = Instant.parse("2026-07-10T12:00:00Z");
		var persistedTask = repository.create(Task.create(OWNER_ID, "Eliminar", "", createdAt));

		// Act
		var deleted = repository.deleteById(OWNER_ID, persistedTask.id());

		// Assert
		assertThat(deleted).isTrue();
		assertThat(repository.findById(OWNER_ID, persistedTask.id())).isEmpty();
	}

	@Test
	void shouldFilterAndPaginateTasksInDatabase() {
		// Arrange
		var createdAt = Instant.parse("2026-07-10T12:00:00Z");
		repository.create(Task.create(OWNER_ID, "Pendiente 1", "", createdAt));
		repository.create(Task.create(OWNER_ID, "Pendiente 2", "", createdAt.plusSeconds(1)));
		var completed = repository.create(Task.create(OWNER_ID, "Completada", "", createdAt.plusSeconds(2)))
				.withStatus(TaskStatus.COMPLETED);
		repository.update(completed);

		// Act
		var result = repository.findPage(OWNER_ID, Optional.of(TaskStatus.PENDING), 0, 1);

		// Assert
		assertThat(result.items()).hasSize(1);
		assertThat(result.totalElements()).isEqualTo(2);
		assertThat(result.totalPages()).isEqualTo(2);
		assertThat(result.page()).isZero();
		assertThat(result.size()).isEqualTo(1);
	}

	@Test
	void shouldIsolateTasksBetweenOwners() {
		// Arrange
		var createdAt = Instant.parse("2026-07-10T12:00:00Z");
		var otherOwner = userRepository.saveAndFlush(new UserAccountEntity(
				"other-owner",
				"{noop}not-used",
				UserRole.USER,
				true,
				createdAt,
				createdAt));
		var ownTask = repository.create(Task.create(OWNER_ID, "Tarea propia", "", createdAt));
		var foreignTask = repository.create(Task.create(
				otherOwner.getId(),
				"Tarea ajena",
				"",
				createdAt.plusSeconds(1)));

		// Act
		var ownTasks = repository.findAll(OWNER_ID);
		var foreignTaskViewedAsOwner = repository.findById(OWNER_ID, foreignTask.id());

		// Assert
		assertThat(ownTasks).containsExactly(ownTask);
		assertThat(foreignTaskViewedAsOwner).isEmpty();
	}
}
