package org.taskmanager.jlortega.task.presentation.api.v1;

import org.taskmanager.jlortega.identity.application.CurrentUserProvider;
import org.taskmanager.jlortega.task.application.TaskConflictException;
import org.taskmanager.jlortega.task.application.TaskPage;
import org.taskmanager.jlortega.task.application.TaskService;
import org.taskmanager.jlortega.task.domain.Task;
import org.taskmanager.jlortega.task.domain.TaskStatus;
import org.taskmanager.jlortega.task.presentation.api.v1.mapper.TaskApiMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class TaskRestControllerTests {

	private static final String API_PATH = "/api/v1/tasks";
	private static final UUID OWNER_ID = UUID.fromString("01980c1d-0a40-7000-8000-000000000010");
	private static final UUID TASK_ID = UUID.fromString("01980c1d-0a40-7000-8000-000000000001");
	private static final Instant CREATED_AT = Instant.parse("2026-07-10T12:00:00Z");

	private TaskService taskService;
	private CurrentUserProvider currentUserProvider;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		taskService = mock(TaskService.class);
		currentUserProvider = mock(CurrentUserProvider.class);
		when(currentUserProvider.requireUserId()).thenReturn(OWNER_ID);
		var controller = new TaskRestController(taskService, new TaskApiMapper(), currentUserProvider);
		var validator = new LocalValidatorFactoryBean();
		validator.afterPropertiesSet();
		mockMvc = MockMvcBuilders.standaloneSetup(controller)
				.setControllerAdvice(new TaskApiExceptionHandler())
				.setValidator(validator)
				.build();
	}

	@Test
	void shouldReturnDefaultEmptyTaskPage() throws Exception {
		// Arrange
		when(taskService.findPage(OWNER_ID, Optional.empty(), 0, 20))
				.thenReturn(new TaskPage(List.of(), 0, 0, 0, 20));
		var request = get(API_PATH);

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(content().json("""
						{
						  "items": [],
						  "page": 0,
						  "size": 20,
						  "totalElements": 0,
						  "totalPages": 0
						}
						""", JsonCompareMode.STRICT));
		verify(taskService).findPage(OWNER_ID, Optional.empty(), 0, 20);
	}

	@Test
	void shouldReturnFilteredAndPaginatedTasks() throws Exception {
		// Arrange
		var task = task(TaskStatus.COMPLETED, 3);
		when(taskService.findPage(OWNER_ID, Optional.of(TaskStatus.COMPLETED), 2, 5))
				.thenReturn(new TaskPage(List.of(task), 11, 3, 2, 5));
		var request = get(API_PATH)
				.param("status", "COMPLETED")
				.param("page", "2")
				.param("size", "5");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(content().json("""
						{
						  "items": [
						    {
						      "id": "01980c1d-0a40-7000-8000-000000000001",
						      "title": "Aprender API REST",
						      "description": "Crear endpoints v1",
						      "status": "COMPLETED",
						      "createdAt": "2026-07-10T12:00:00Z",
						      "version": 3
						    }
						  ],
						  "page": 2,
						  "size": 5,
						  "totalElements": 11,
						  "totalPages": 3
						}
						""", JsonCompareMode.STRICT));
		verify(taskService).findPage(OWNER_ID, Optional.of(TaskStatus.COMPLETED), 2, 5);
	}

	@Test
	void shouldRejectInvalidStatusFilterWithoutCallingService() throws Exception {
		// Arrange
		var request = get(API_PATH).param("status", "ARCHIVED");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.type").value("urn:task-manager:problem:invalid-parameter"))
				.andExpect(jsonPath("$.title").value("Parámetro no válido"))
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.detail").value("Uno de los parámetros no tiene un formato válido."))
				.andExpect(jsonPath("$.instance").value(API_PATH))
				.andExpect(jsonPath("$.errors[0].field").value("status"));
		verifyNoInteractions(taskService);
	}

	@Test
	void shouldRejectNegativePageWithoutCallingService() throws Exception {
		// Arrange
		var request = get(API_PATH).param("page", "-1");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.type").value("urn:task-manager:problem:invalid-parameter"))
				.andExpect(jsonPath("$.title").value("Parámetro no válido"))
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.detail").value("Los parámetros de la petición no son válidos."))
				.andExpect(jsonPath("$.instance").value(API_PATH))
				.andExpect(jsonPath("$.errors[0].field").value("page"))
				.andExpect(jsonPath("$.errors[0].message")
						.value("La página no puede ser negativa"));
		verifyNoInteractions(taskService);
	}

	@ParameterizedTest
	@ValueSource(strings = {"0", "101"})
	void shouldRejectInvalidPageSizeWithoutCallingService(String size) throws Exception {
		// Arrange
		var request = get(API_PATH).param("size", size);

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.detail").value("Los parámetros de la petición no son válidos."))
				.andExpect(jsonPath("$.errors[0].field").value("size"));
		verifyNoInteractions(taskService);
	}

	@Test
	void shouldReturnTaskById() throws Exception {
		// Arrange
		var task = task(TaskStatus.PENDING, 0);
		when(taskService.findById(OWNER_ID, TASK_ID)).thenReturn(Optional.of(task));
		var request = get(API_PATH + "/{id}", TASK_ID);

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.ETAG, "\"0\""))
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(content().json(taskJson("PENDING", 0), JsonCompareMode.STRICT));
		verify(taskService).findById(OWNER_ID, TASK_ID);
	}

	@Test
	void shouldReturnNotFoundProblemWhenTaskDoesNotExist() throws Exception {
		// Arrange
		when(taskService.findById(OWNER_ID, TASK_ID)).thenReturn(Optional.empty());
		var request = get(API_PATH + "/{id}", TASK_ID);

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isNotFound())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.type").value("urn:task-manager:problem:task-not-found"))
				.andExpect(jsonPath("$.title").value("Tarea no encontrada"))
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.detail").value("No existe la tarea " + TASK_ID))
				.andExpect(jsonPath("$.instance").value(API_PATH + "/" + TASK_ID));
		verify(taskService).findById(OWNER_ID, TASK_ID);
	}

	@Test
	void shouldRejectInvalidUuidWithoutCallingService() throws Exception {
		// Arrange
		var request = get(API_PATH + "/not-a-uuid");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.type").value("urn:task-manager:problem:invalid-parameter"))
				.andExpect(jsonPath("$.title").value("Parámetro no válido"))
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.detail").value("Uno de los parámetros no tiene un formato válido."))
				.andExpect(jsonPath("$.instance").value(API_PATH + "/not-a-uuid"))
				.andExpect(jsonPath("$.errors[0].field").value("id"));
		verifyNoInteractions(taskService);
	}

	@Test
	void shouldCreateTaskAndReturnLocation() throws Exception {
		// Arrange
		var task = task(TaskStatus.PENDING, 0);
		when(taskService.create(OWNER_ID, "Aprender API REST", "Crear endpoints v1")).thenReturn(task);
		var request = post(API_PATH)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "title": "Aprender API REST",
						  "description": "Crear endpoints v1"
						}
						""");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isCreated())
				.andExpect(header().string(
						"Location",
						"http://localhost" + API_PATH + "/" + TASK_ID))
				.andExpect(header().string(HttpHeaders.ETAG, "\"0\""))
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(content().json(taskJson("PENDING", 0), JsonCompareMode.STRICT));
		verify(taskService).create(OWNER_ID, "Aprender API REST", "Crear endpoints v1");
	}

	@Test
	void shouldRejectInvalidCreateBodyWithoutCallingService() throws Exception {
		// Arrange
		var request = post(API_PATH)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "title": " ",
						  "description": "Sin título"
						}
						""");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.type").value("urn:task-manager:problem:validation"))
				.andExpect(jsonPath("$.title").value("Datos no válidos"))
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.detail").value("La petición contiene datos no válidos."))
				.andExpect(jsonPath("$.instance").value(API_PATH))
				.andExpect(jsonPath("$.errors[0].field").value("title"))
				.andExpect(jsonPath("$.errors[0].message").value("El título es obligatorio"));
		verifyNoInteractions(taskService);
	}

	@Test
	void shouldUpdateTask() throws Exception {
		// Arrange
		var updatedTask = new Task(
				TASK_ID,
				OWNER_ID,
				"Contrato actualizado",
				"Versión nueva",
				TaskStatus.PENDING,
				CREATED_AT,
				4);
		when(taskService.replace(OWNER_ID, TASK_ID, 3, "Contrato actualizado", "Versión nueva", TaskStatus.PENDING))
				.thenReturn(updatedTask);
		var request = put(API_PATH + "/{id}", TASK_ID)
				.header(HttpHeaders.IF_MATCH, "\"3\"")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "title": "Contrato actualizado",
						  "description": "Versión nueva",
						  "status": "PENDING"
						}
						""");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.ETAG, "\"4\""))
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(content().json("""
						{
						  "id": "01980c1d-0a40-7000-8000-000000000001",
						  "title": "Contrato actualizado",
						  "description": "Versión nueva",
						  "status": "PENDING",
						  "createdAt": "2026-07-10T12:00:00Z",
						  "version": 4
						}
						""", JsonCompareMode.STRICT));
		verify(taskService).replace(OWNER_ID, TASK_ID, 3, "Contrato actualizado", "Versión nueva", TaskStatus.PENDING);
	}

	@Test
	void shouldRejectUpdateWithoutIfMatchHeaderWithoutCallingService() throws Exception {
		// Arrange
		var request = put(API_PATH + "/{id}", TASK_ID)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "title": "Contrato actualizado",
						  "description": "Versión nueva",
						  "status": "PENDING"
						}
						""");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.type").value("urn:task-manager:problem:invalid-precondition"))
				.andExpect(jsonPath("$.errors[0].field").value("If-Match"));
		verifyNoInteractions(taskService);
	}

	@Test
	void shouldRejectUpdateWithoutStatusWithoutCallingService() throws Exception {
		// Arrange
		var request = put(API_PATH + "/{id}", TASK_ID)
				.header(HttpHeaders.IF_MATCH, "\"3\"")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "title": "Contrato actualizado",
						  "description": "Versión nueva"
						}
						""");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.detail").value("La petición contiene datos no válidos."))
				.andExpect(jsonPath("$.errors[0].field").value("status"))
				.andExpect(jsonPath("$.errors[0].message").value("El estado es obligatorio"));
		verifyNoInteractions(taskService);
	}

	@Test
	void shouldReturnConflictProblemForStaleUpdate() throws Exception {
		// Arrange
		when(taskService.replace(OWNER_ID, TASK_ID, 2, "Versión obsoleta", "", TaskStatus.PENDING))
				.thenThrow(new TaskConflictException(TASK_ID));
		var request = put(API_PATH + "/{id}", TASK_ID)
				.header(HttpHeaders.IF_MATCH, "\"2\"")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "title": "Versión obsoleta",
						  "description": "",
						  "status": "PENDING"
						}
						""");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isConflict())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.type").value("urn:task-manager:problem:version-conflict"))
				.andExpect(jsonPath("$.title").value("Conflicto de versión"))
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.detail")
						.value("La tarea ha cambiado. Recarga sus datos antes de volver a intentarlo."))
				.andExpect(jsonPath("$.instance").value(API_PATH + "/" + TASK_ID));
		verify(taskService).replace(OWNER_ID, TASK_ID, 2, "Versión obsoleta", "", TaskStatus.PENDING);
	}

	@Test
	void shouldUpdateTaskStatusWithExpectedVersion() throws Exception {
		// Arrange
		var completedTask = task(TaskStatus.COMPLETED, 4);
		when(taskService.setStatus(OWNER_ID, TASK_ID, 3, TaskStatus.COMPLETED)).thenReturn(completedTask);
		var request = patch(API_PATH + "/{id}/status", TASK_ID)
				.header(HttpHeaders.IF_MATCH, "\"3\"")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "status": "COMPLETED"
						}
						""");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.ETAG, "\"4\""))
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(content().json(taskJson("COMPLETED", 4), JsonCompareMode.STRICT));
		verify(taskService).setStatus(OWNER_ID, TASK_ID, 3, TaskStatus.COMPLETED);
	}

	@Test
	void shouldRejectStatusChangeWithoutIfMatchHeaderWithoutCallingService() throws Exception {
		// Arrange
		var request = patch(API_PATH + "/{id}/status", TASK_ID)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "status": "COMPLETED"
						}
						""");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.type").value("urn:task-manager:problem:invalid-precondition"))
				.andExpect(jsonPath("$.errors[0].field").value("If-Match"));
		verifyNoInteractions(taskService);
	}

	@Test
	void shouldRejectInvalidStatusBodyWithoutCallingService() throws Exception {
		// Arrange
		var request = patch(API_PATH + "/{id}/status", TASK_ID)
				.header(HttpHeaders.IF_MATCH, "\"3\"")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "status": "ARCHIVED"
						}
						""");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.type").value("urn:task-manager:problem:invalid-request"))
				.andExpect(jsonPath("$.title").value("Petición no válida"))
				.andExpect(jsonPath("$.status").value(400))
				.andExpect(jsonPath("$.detail").value("El cuerpo de la petición no tiene un formato válido."))
				.andExpect(jsonPath("$.instance").value(API_PATH + "/" + TASK_ID + "/status"));
		verifyNoInteractions(taskService);
	}

	@Test
	void shouldDeleteTaskWithoutResponseBody() throws Exception {
		// Arrange
		var request = delete(API_PATH + "/{id}", TASK_ID)
				.header(HttpHeaders.IF_MATCH, "\"3\"");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isNoContent())
				.andExpect(content().string(""));
		verify(taskService).delete(OWNER_ID, TASK_ID, 3);
	}

	@Test
	void shouldRejectDeleteWithoutIfMatchHeader() throws Exception {
		// Arrange
		var request = delete(API_PATH + "/{id}", TASK_ID);

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.type").value("urn:task-manager:problem:invalid-precondition"))
				.andExpect(jsonPath("$.errors[0].field").value("If-Match"));
		verifyNoInteractions(taskService);
	}

	@Test
	void shouldRejectMalformedIfMatchHeader() throws Exception {
		// Arrange
		var request = delete(API_PATH + "/{id}", TASK_ID)
				.header(HttpHeaders.IF_MATCH, "3");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.type").value("urn:task-manager:problem:invalid-precondition"));
		verifyNoInteractions(taskService);
	}

	@Test
	void shouldReturnConflictForStaleDelete() throws Exception {
		// Arrange
		doThrow(new TaskConflictException(TASK_ID)).when(taskService).delete(OWNER_ID, TASK_ID, 2);
		var request = delete(API_PATH + "/{id}", TASK_ID)
				.header(HttpHeaders.IF_MATCH, "\"2\"");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isConflict())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.type").value("urn:task-manager:problem:version-conflict"));
		verify(taskService).delete(OWNER_ID, TASK_ID, 2);
	}

	private static Task task(TaskStatus status, long version) {
		return new Task(
				TASK_ID,
				OWNER_ID,
				"Aprender API REST",
				"Crear endpoints v1",
				status,
				CREATED_AT,
				version);
	}

	private static String taskJson(String status, long version) {
		return """
				{
				  "id": "01980c1d-0a40-7000-8000-000000000001",
				  "title": "Aprender API REST",
				  "description": "Crear endpoints v1",
				  "status": "%s",
				  "createdAt": "2026-07-10T12:00:00Z",
				  "version": %d
				}
				""".formatted(status, version);
	}
}
