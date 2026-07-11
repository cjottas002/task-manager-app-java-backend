package org.taskmanager.jlortega.task.infrastructure.persistence.repository;

import org.taskmanager.jlortega.task.domain.TaskStatus;
import org.taskmanager.jlortega.task.infrastructure.persistence.entity.TaskEntity;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class TaskJpaRepositoryTests {

	private static final UUID OWNER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

	private final TaskJpaRepository repository;

	@Autowired
	TaskJpaRepositoryTests(TaskJpaRepository repository) {
		this.repository = repository;
	}

	@Test
	void shouldPersistTask() {
		// Arrange
		var entity = new TaskEntity(OWNER_ID, "Aprender JPA", "Comparar JPA con Entity Framework");

		// Act
		var savedEntity = repository.saveAndFlush(entity);
		var result = repository.findByOwnerIdAndId(OWNER_ID, savedEntity.getId());

		// Assert
		assertThat(result).isPresent();
		assertThat(result.orElseThrow().getOwnerId()).isEqualTo(OWNER_ID);
		assertThat(result.orElseThrow().getTitle()).isEqualTo("Aprender JPA");
		assertThat(result.orElseThrow().getStatus()).isEqualTo(TaskStatus.PENDING);
		assertThat(result.orElseThrow().getCreatedAt()).isNotNull();
	}
}
