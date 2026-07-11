package org.taskmanager.jlortega.task.application;

import org.taskmanager.jlortega.task.application.port.TaskRepository;
import org.taskmanager.jlortega.task.domain.Task;
import org.taskmanager.jlortega.task.domain.TaskStatus;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class TaskApplicationServiceTests {

	private static final Instant NOW = Instant.parse("2026-07-10T12:00:00Z");
	private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
	private static final UUID OWNER_ID = UUID.fromString("01980c1d-0a40-7000-8000-000000000010");
	private static final UUID TASK_ID = UUID.fromString("01980c1d-0a40-7000-8000-000000000001");

	@Test
	void shouldCreatePendingTask() {
		// Arrange
		var repository = mock(TaskRepository.class);
		var service = new TaskApplicationService(repository, CLOCK);
		var persistedTask = new Task(
				TASK_ID,
				OWNER_ID,
				"Aprender Spring Data JPA",
					"Sustituir el almacenamiento en memoria",
					TaskStatus.PENDING,
					NOW,
					0);
		var captor = ArgumentCaptor.forClass(Task.class);
		when(repository.create(org.mockito.ArgumentMatchers.any(Task.class)))
				.thenReturn(persistedTask);

		// Act
		var result = service.create(
				OWNER_ID,
				"Aprender Spring Data JPA",
				"Sustituir el almacenamiento en memoria");

		// Assert
		verify(repository).create(captor.capture());
		assertThat(captor.getValue().isNew()).isTrue();
		assertThat(captor.getValue().ownerId()).isEqualTo(OWNER_ID);
		assertThat(captor.getValue().status()).isEqualTo(TaskStatus.PENDING);
		assertThat(captor.getValue().createdAt()).isEqualTo(NOW);
		assertThat(result.id()).isEqualTo(TASK_ID);
	}

	@Test
	void shouldReturnTasksFromRepository() {
		// Arrange
		var repository = mock(TaskRepository.class);
		var service = new TaskApplicationService(repository, CLOCK);
		var expectedTasks = List.of(new Task(
				TASK_ID, OWNER_ID, "Tarea persistida", "", TaskStatus.PENDING, NOW, 0));
		when(repository.findAll(OWNER_ID)).thenReturn(expectedTasks);

		// Act
		var result = service.findAll(OWNER_ID);

		// Assert
		assertThat(result).isSameAs(expectedTasks);
		verify(repository).findAll(OWNER_ID);
	}

	@Test
	void shouldReturnFilteredTaskPageFromRepository() {
		// Arrange
		var repository = mock(TaskRepository.class);
		var service = new TaskApplicationService(repository, CLOCK);
		var expectedPage = new TaskPage(List.of(), 0, 0, 0, 20);
		when(repository.findPage(OWNER_ID, Optional.of(TaskStatus.PENDING), 0, 20)).thenReturn(expectedPage);

		// Act
		var result = service.findPage(OWNER_ID, Optional.of(TaskStatus.PENDING), 0, 20);

		// Assert
		assertThat(result).isSameAs(expectedPage);
		verify(repository).findPage(OWNER_ID, Optional.of(TaskStatus.PENDING), 0, 20);
	}

	@Test
	void shouldRejectPageSizeOutsideAllowedRange() {
		// Arrange
		var repository = mock(TaskRepository.class);
		var service = new TaskApplicationService(repository, CLOCK);

		// Act
		var exception = catchThrowable(() -> service.findPage(OWNER_ID, Optional.empty(), 0, 101));

		// Assert
		assertThat(exception)
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("El tamaño de página debe estar entre 1 y 100");
		verifyNoInteractions(repository);
	}

	@Test
	void shouldRejectBlankTitleBeforeUsingRepository() {
		// Arrange
		var repository = mock(TaskRepository.class);
		var service = new TaskApplicationService(repository, CLOCK);

		// Act
		var exception = catchThrowable(() -> service.create(OWNER_ID, "  ", "Sin título"));

		// Assert
		assertThat(exception)
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("El título es obligatorio");
		verifyNoInteractions(repository);
	}

	@Test
	void shouldRejectTitleLongerThanDomainLimit() {
		// Arrange
		var repository = mock(TaskRepository.class);
		var service = new TaskApplicationService(repository, CLOCK);
		var tooLongTitle = "x".repeat(Task.MAX_TITLE_LENGTH + 1);

		// Act
		var exception = catchThrowable(() -> service.create(OWNER_ID, tooLongTitle, ""));

		// Assert
		assertThat(exception)
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessage("El título no puede superar los 150 caracteres");
		verifyNoInteractions(repository);
	}

	@Test
	void shouldUpdateTaskDetails() {
		// Arrange
		var repository = mock(TaskRepository.class);
		var service = new TaskApplicationService(repository, CLOCK);
		var currentTask = new Task(TASK_ID, OWNER_ID, "Título anterior", "", TaskStatus.PENDING, NOW, 4);
		var updatedTask = currentTask.updateDetails("Título nuevo", "Descripción nueva");
		var captor = ArgumentCaptor.forClass(Task.class);
		when(repository.findById(OWNER_ID, TASK_ID)).thenReturn(Optional.of(currentTask));
		when(repository.update(any(Task.class))).thenReturn(Optional.of(updatedTask));

		// Act
		var result = service.update(OWNER_ID, TASK_ID, 4, "Título nuevo", "Descripción nueva");

		// Assert
		verify(repository).update(captor.capture());
		assertThat(captor.getValue().title()).isEqualTo("Título nuevo");
		assertThat(captor.getValue().description()).isEqualTo("Descripción nueva");
		assertThat(result).isEqualTo(updatedTask);
	}

	@Test
	void shouldRejectStaleTaskUpdate() {
		// Arrange
		var repository = mock(TaskRepository.class);
		var service = new TaskApplicationService(repository, CLOCK);
		var currentTask = new Task(TASK_ID, OWNER_ID, "Versión actual", "", TaskStatus.PENDING, NOW, 3);
		when(repository.findById(OWNER_ID, TASK_ID)).thenReturn(Optional.of(currentTask));

		// Act
		var exception = catchThrowable(() -> service.update(OWNER_ID, TASK_ID, 2, "Versión antigua", ""));

		// Assert
		assertThat(exception).isInstanceOf(TaskConflictException.class);
		verify(repository, never()).update(any(Task.class));
	}

	@Test
	void shouldReplaceTitleDescriptionAndStatusAtomically() {
		// Arrange
		var repository = mock(TaskRepository.class);
		var service = new TaskApplicationService(repository, CLOCK);
		var currentTask = new Task(TASK_ID, OWNER_ID, "Título anterior", "", TaskStatus.PENDING, NOW, 4);
		var replacedTask = currentTask.updateDetails("Título nuevo", "Descripción nueva")
				.withStatus(TaskStatus.COMPLETED);
		var captor = ArgumentCaptor.forClass(Task.class);
		when(repository.findById(OWNER_ID, TASK_ID)).thenReturn(Optional.of(currentTask));
		when(repository.update(any(Task.class))).thenReturn(Optional.of(replacedTask));

		// Act
		var result = service.replace(
				OWNER_ID, TASK_ID, 4, "Título nuevo", "Descripción nueva", TaskStatus.COMPLETED);

		// Assert
		verify(repository).update(captor.capture());
		assertThat(captor.getValue().title()).isEqualTo("Título nuevo");
		assertThat(captor.getValue().description()).isEqualTo("Descripción nueva");
		assertThat(captor.getValue().status()).isEqualTo(TaskStatus.COMPLETED);
		assertThat(result).isEqualTo(replacedTask);
	}

	@Test
	void shouldRejectStaleReplace() {
		// Arrange
		var repository = mock(TaskRepository.class);
		var service = new TaskApplicationService(repository, CLOCK);
		var currentTask = new Task(TASK_ID, OWNER_ID, "Versión actual", "", TaskStatus.PENDING, NOW, 3);
		when(repository.findById(OWNER_ID, TASK_ID)).thenReturn(Optional.of(currentTask));

		// Act
		var exception = catchThrowable(() ->
				service.replace(OWNER_ID, TASK_ID, 2, "Versión antigua", "", TaskStatus.COMPLETED));

		// Assert
		assertThat(exception).isInstanceOf(TaskConflictException.class);
		verify(repository, never()).update(any(Task.class));
	}

	@Test
	void shouldSetTaskStatus() {
		// Arrange
		var repository = mock(TaskRepository.class);
		var service = new TaskApplicationService(repository, CLOCK);
		var currentTask = new Task(TASK_ID, OWNER_ID, "Completar", "", TaskStatus.PENDING, NOW, 0);
		var completedTask = currentTask.withStatus(TaskStatus.COMPLETED);
		when(repository.findById(OWNER_ID, TASK_ID)).thenReturn(Optional.of(currentTask));
		when(repository.update(any(Task.class))).thenReturn(Optional.of(completedTask));

		// Act
		var result = service.setStatus(OWNER_ID, TASK_ID, 0, TaskStatus.COMPLETED);

		// Assert
		assertThat(result.status()).isEqualTo(TaskStatus.COMPLETED);
		verify(repository).update(completedTask);
	}

	@Test
	void shouldDeleteExistingTask() {
		// Arrange
		var repository = mock(TaskRepository.class);
		var service = new TaskApplicationService(repository, CLOCK);
		var currentTask = new Task(TASK_ID, OWNER_ID, "Eliminar", "", TaskStatus.PENDING, NOW, 2);
		when(repository.findById(OWNER_ID, TASK_ID)).thenReturn(Optional.of(currentTask));
		when(repository.deleteById(OWNER_ID, TASK_ID)).thenReturn(true);

		// Act
		service.delete(OWNER_ID, TASK_ID, 2);

		// Assert
		verify(repository).deleteById(OWNER_ID, TASK_ID);
	}

	@Test
	void shouldFailWhenDeletingMissingTask() {
		// Arrange
		var repository = mock(TaskRepository.class);
		var service = new TaskApplicationService(repository, CLOCK);
		when(repository.findById(OWNER_ID, TASK_ID)).thenReturn(Optional.empty());

		// Act
		var exception = catchThrowable(() -> service.delete(OWNER_ID, TASK_ID, 0));

		// Assert
		assertThat(exception)
				.isInstanceOf(TaskNotFoundException.class)
				.hasMessageContaining(TASK_ID.toString());
	}

	@Test
	void shouldRejectDeletingStaleTaskVersion() {
		// Arrange
		var repository = mock(TaskRepository.class);
		var service = new TaskApplicationService(repository, CLOCK);
		var currentTask = new Task(TASK_ID, OWNER_ID, "Versión actual", "", TaskStatus.PENDING, NOW, 3);
		when(repository.findById(OWNER_ID, TASK_ID)).thenReturn(Optional.of(currentTask));

		// Act
		var exception = catchThrowable(() -> service.delete(OWNER_ID, TASK_ID, 2));

		// Assert
		assertThat(exception).isInstanceOf(TaskConflictException.class);
		verify(repository, never()).deleteById(OWNER_ID, TASK_ID);
	}
}
