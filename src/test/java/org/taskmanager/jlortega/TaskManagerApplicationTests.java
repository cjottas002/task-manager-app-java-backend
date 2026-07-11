package org.taskmanager.jlortega;

import org.taskmanager.jlortega.identity.domain.UserRole;
import org.taskmanager.jlortega.identity.infrastructure.security.UserPrincipal;
import org.taskmanager.jlortega.task.application.TaskService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TaskManagerApplicationTests {
	private static final UUID DEMO_USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
	private static final UserPrincipal DEMO_USER = new UserPrincipal(
			DEMO_USER_ID,
			"demo",
			"{noop}unused",
			UserRole.USER,
			true);

	private final MockMvc mockMvc;
	private final TaskService taskService;

	@Autowired
	TaskManagerApplicationTests(MockMvc mockMvc, TaskService taskService) {
		this.mockMvc = mockMvc;
		this.taskService = taskService;
	}

	@Test
	void shouldRedirectHomeToTaskList() throws Exception {
		// Arrange
		var request = get("/").with(user(DEMO_USER));

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/tasks"));
	}

	@Test
	void shouldRenderTaskListPage() throws Exception {
		// Arrange
		var request = get("/tasks").with(user(DEMO_USER));

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isOk())
				.andExpect(content().string(containsString("Lista de tareas")))
				.andExpect(content().string(containsString("No hay tareas en esta vista")));
	}

	@Test
	@Transactional
	void shouldRenderSingularTaskSummary() throws Exception {
		// Arrange
		taskService.create(DEMO_USER_ID, "Única tarea", "");
		var request = get("/tasks").with(user(DEMO_USER));

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isOk())
				.andExpect(content().string(containsString("1 tarea en este espacio")));
	}

	@Test
	@Transactional
	void shouldRenderAccessiblePaginationAndPreserveFilter() throws Exception {
		// Arrange
		taskService.create(DEMO_USER_ID, "Primera tarea", "");
		taskService.create(DEMO_USER_ID, "Segunda tarea", "");
		var request = get("/tasks")
				.with(user(DEMO_USER))
				.param("status", "pending")
				.param("size", "1");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isOk())
				.andExpect(content().string(containsString("Paginación de tareas")))
				.andExpect(content().string(containsString("Página 1 de 2")))
				.andExpect(content().string(containsString("Ir a la página siguiente")))
				.andExpect(content().string(containsString("status=pending&amp;page=1&amp;size=1")));
	}

	@Test
	void shouldRenderTaskForm() throws Exception {
		// Arrange
		var request = get("/tasks/new").with(user(DEMO_USER));

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isOk())
				.andExpect(content().string(containsString("Nueva tarea")))
				.andExpect(content().string(containsString("Crear tarea")));
	}

	@Test
	void shouldShowValidationErrors() throws Exception {
		// Arrange
		var request = post("/tasks")
				.with(user(DEMO_USER))
				.with(csrf())
				.param("title", "")
				.param("description", "Sin título");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isOk())
				.andExpect(content().string(containsString("Escribe un título para la tarea")));
	}

	@Test
	void shouldRenderBadRequestForInvalidTaskId() throws Exception {
		// Arrange
		var request = get("/tasks/not-a-uuid/edit").with(user(DEMO_USER));

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isBadRequest())
				.andExpect(content().string(containsString("Solicitud no válida")));
	}

	@Test
	@Transactional
	void shouldRenderConflictForStaleTaskVersion() throws Exception {
		// Arrange
		var task = taskService.create(DEMO_USER_ID, "Versión inicial", "");
		taskService.update(DEMO_USER_ID, task.id(), task.version(), "Versión actual", "");
		var request = post("/tasks/{id}", task.id())
				.with(user(DEMO_USER))
				.with(csrf())
				.param("version", Long.toString(task.version()))
				.param("title", "Versión obsoleta")
				.param("description", "");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isConflict())
				.andExpect(content().string(containsString("La tarea ha cambiado")));
	}

	@Test
	void shouldRedirectAnonymousUserToLogin() throws Exception {
		// Arrange
		var request = get("/tasks");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/login"));
	}

}
