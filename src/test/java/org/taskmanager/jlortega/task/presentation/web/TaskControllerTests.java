package org.taskmanager.jlortega.task.presentation.web;

import org.taskmanager.jlortega.identity.application.CurrentUserProvider;
import org.taskmanager.jlortega.task.application.TaskPage;
import org.taskmanager.jlortega.task.application.TaskService;
import org.taskmanager.jlortega.task.domain.Task;
import org.taskmanager.jlortega.task.domain.TaskStatus;
import org.taskmanager.jlortega.task.presentation.web.mapper.TaskViewModelMapper;
import org.taskmanager.jlortega.task.presentation.web.model.TaskListViewModel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

class TaskControllerTests {

	private static final UUID OWNER_ID = UUID.fromString("01980c1d-0a40-7000-8000-000000000010");
	private static final UUID TASK_ID = UUID.fromString("01980c1d-0a40-7000-8000-000000000001");
	private static final Instant CREATED_AT = Instant.parse("2026-07-10T18:00:00Z");

	private TaskService taskService;
	private CurrentUserProvider currentUserProvider;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		taskService = mock(TaskService.class);
		currentUserProvider = mock(CurrentUserProvider.class);
		when(currentUserProvider.requireUserId()).thenReturn(OWNER_ID);
		var controller = new TaskController(taskService, new TaskViewModelMapper(), currentUserProvider);
		var validator = new LocalValidatorFactoryBean();
		validator.afterPropertiesSet();
		mockMvc = MockMvcBuilders.standaloneSetup(controller)
				.setControllerAdvice(new TaskWebExceptionHandler())
				.setValidator(validator)
				.build();
	}

	@Test
	void shouldRedirectHomeToTaskList() throws Exception {
		// Arrange
		var request = get("/");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/tasks"));
	}

	@Test
	void shouldExposeTasksToListView() throws Exception {
		// Arrange
		var task = new Task(
				TASK_ID,
				OWNER_ID,
				"Construir el listado",
					"Mostrar datos persistidos",
					TaskStatus.PENDING,
					CREATED_AT,
					0);
		when(taskService.findPage(OWNER_ID, Optional.empty(), 0, 20))
				.thenReturn(new TaskPage(List.of(task), 1, 1, 0, 20));
		when(taskService.findPage(OWNER_ID, Optional.of(TaskStatus.PENDING), 0, 1))
				.thenReturn(new TaskPage(List.of(task), 1, 1, 0, 1));
		var request = get("/tasks");

		// Act
		var result = mockMvc.perform(request).andReturn();

		// Assert
		assertThat(result.getResponse().getStatus()).isEqualTo(200);
		assertThat(result.getModelAndView()).isNotNull();
		assertThat(result.getModelAndView().getViewName()).isEqualTo("tasks/list");
		var page = (TaskListViewModel) result.getModelAndView().getModel().get("page");
		assertThat(page.total()).isEqualTo(1);
		assertThat(page.pending()).isEqualTo(1);
		assertThat(page.completed()).isZero();
		assertThat(page.activeFilter()).isEqualTo("all");
		assertThat(page.filteredTotal()).isOne();
		assertThat(page.currentPage()).isZero();
		assertThat(page.pageSize()).isEqualTo(20);
		assertThat(page.totalPages()).isOne();
		assertThat(page.hasPrevious()).isFalse();
		assertThat(page.hasNext()).isFalse();
		assertThat(page.tasks().getFirst().reference()).isEqualTo("01980C1D");
		verify(taskService).findPage(OWNER_ID, Optional.empty(), 0, 20);
		verify(taskService).findPage(OWNER_ID, Optional.of(TaskStatus.PENDING), 0, 1);
		verify(taskService, never()).findAll(OWNER_ID);
	}

	@Test
	void shouldPreserveFilterAndExposeGlobalTotalsForRequestedPage() throws Exception {
		// Arrange
		var task = new Task(
				TASK_ID,
				OWNER_ID,
				"Tarea completada",
				"",
				TaskStatus.COMPLETED,
				CREATED_AT,
				2);
		when(taskService.findPage(OWNER_ID, Optional.of(TaskStatus.COMPLETED), 1, 5))
				.thenReturn(new TaskPage(List.of(task), 11, 3, 1, 5));
		when(taskService.findPage(OWNER_ID, Optional.empty(), 0, 1))
				.thenReturn(new TaskPage(List.of(), 30, 30, 0, 1));
		when(taskService.findPage(OWNER_ID, Optional.of(TaskStatus.PENDING), 0, 1))
				.thenReturn(new TaskPage(List.of(), 19, 19, 0, 1));
		var request = get("/tasks")
				.param("status", "completed")
				.param("page", "1")
				.param("size", "5");

		// Act
		var result = mockMvc.perform(request).andReturn();

		// Assert
		assertThat(result.getResponse().getStatus()).isEqualTo(200);
		var page = (TaskListViewModel) result.getModelAndView().getModel().get("page");
		assertThat(page.activeFilter()).isEqualTo("completed");
		assertThat(page.total()).isEqualTo(30);
		assertThat(page.pending()).isEqualTo(19);
		assertThat(page.completed()).isEqualTo(11);
		assertThat(page.filteredTotal()).isEqualTo(11);
		assertThat(page.currentPage()).isOne();
		assertThat(page.pageSize()).isEqualTo(5);
		assertThat(page.totalPages()).isEqualTo(3);
		assertThat(page.hasPrevious()).isTrue();
		assertThat(page.hasNext()).isTrue();
		assertThat(page.firstItem()).isEqualTo(6);
		assertThat(page.lastItem()).isEqualTo(10);
		verify(taskService).findPage(OWNER_ID, Optional.of(TaskStatus.COMPLETED), 1, 5);
		verify(taskService).findPage(OWNER_ID, Optional.empty(), 0, 1);
		verify(taskService).findPage(OWNER_ID, Optional.of(TaskStatus.PENDING), 0, 1);
	}

	@Test
	void shouldBoundNegativePageAndOversizedPageSize() throws Exception {
		// Arrange
		when(taskService.findPage(OWNER_ID, Optional.empty(), 0, 50))
				.thenReturn(new TaskPage(List.of(), 0, 0, 0, 50));
		when(taskService.findPage(OWNER_ID, Optional.of(TaskStatus.PENDING), 0, 1))
				.thenReturn(new TaskPage(List.of(), 0, 0, 0, 1));
		var request = get("/tasks")
				.param("page", "-4")
				.param("size", "500");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isOk());
		verify(taskService).findPage(OWNER_ID, Optional.empty(), 0, 50);
		verify(taskService).findPage(OWNER_ID, Optional.of(TaskStatus.PENDING), 0, 1);
	}

	@Test
	void shouldRedirectPageOutsideAvailableRange() throws Exception {
		// Arrange
		when(taskService.findPage(OWNER_ID, Optional.empty(), 8, 20))
				.thenReturn(new TaskPage(List.of(), 21, 2, 8, 20));
		var request = get("/tasks")
				.param("page", "8")
				.param("size", "20");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/tasks?status=all&page=1&size=20"));
		verify(taskService).findPage(OWNER_ID, Optional.empty(), 8, 20);
	}

	@Test
	void shouldRejectTaskWithoutTitle() throws Exception {
		// Arrange
		var request = post("/tasks")
				.param("title", " ")
				.param("description", "Sin título");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isOk())
				.andExpect(view().name("tasks/form"))
				.andExpect(model().attributeHasFieldErrors("taskForm", "title"));
	}

	@Test
	void shouldCreateValidTask() throws Exception {
		// Arrange
		var request = post("/tasks")
				.param("title", "Nueva tarea")
				.param("description", "Descripción");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/tasks"));
		verify(taskService).create(OWNER_ID, "Nueva tarea", "Descripción");
	}

	@Test
	void shouldUpdateValidTask() throws Exception {
		// Arrange
		var request = post("/tasks/{id}", TASK_ID)
				.param("version", "3")
				.param("title", "Tarea actualizada")
				.param("description", "Descripción actualizada");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/tasks"));
		verify(taskService).update(
				OWNER_ID,
				TASK_ID,
				3,
				"Tarea actualizada",
				"Descripción actualizada");
	}

	@Test
	void shouldSetTaskStatus() throws Exception {
		// Arrange
		var completedTask = new Task(
				TASK_ID,
				OWNER_ID,
				"Completar",
				"",
				TaskStatus.COMPLETED,
				CREATED_AT,
				0);
		when(taskService.setStatus(OWNER_ID, TASK_ID, 0, TaskStatus.COMPLETED)).thenReturn(completedTask);
		var request = post("/tasks/{id}/status", TASK_ID)
				.param("version", "0")
				.param("status", "COMPLETED");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/tasks"));
		verify(taskService).setStatus(OWNER_ID, TASK_ID, 0, TaskStatus.COMPLETED);
	}

	@Test
	void shouldDeleteTask() throws Exception {
		// Arrange
		var request = post("/tasks/{id}/delete", TASK_ID)
				.param("version", "2");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/tasks"));
		verify(taskService).delete(OWNER_ID, TASK_ID, 2);
	}
}
