package org.taskmanager.jlortega.task.presentation.api.v1;

import org.taskmanager.jlortega.task.application.TaskService;
import org.taskmanager.jlortega.task.domain.TaskStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class TaskRestApiIntegrationTests {

	private static final String TASKS_PATH = "/api/v1/tasks";
	private static final UUID OWNER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

	private final MockMvc mockMvc;
	private final ObjectMapper objectMapper;
	private final TaskService taskService;

	@Autowired
	TaskRestApiIntegrationTests(
			MockMvc mockMvc,
			ObjectMapper objectMapper,
			TaskService taskService) {
		this.mockMvc = mockMvc;
		this.objectMapper = objectMapper;
		this.taskService = taskService;
	}

	@Test
	void shouldCompleteCrudFlowThroughHttp() throws Exception {
		// Arrange - crear
		var createRequest = """
				{
				  "title": "Aprender la API REST",
				  "description": "Recorrer el CRUD completo"
				}
				""";

		// Act - crear
		var createResult = mockMvc.perform(post(TASKS_PATH)
					.with(asOwner())
					.contentType(MediaType.APPLICATION_JSON)
					.content(createRequest))
				.andExpect(status().isCreated())
				.andExpect(header().exists("Location"))
				.andExpect(header().string(HttpHeaders.ETAG, "\"0\""))
				.andExpect(jsonPath("$.title").value("Aprender la API REST"))
				.andExpect(jsonPath("$.status").value("PENDING"))
				.andReturn();
		var createdTask = objectMapper.readTree(createResult.getResponse().getContentAsString());
		var taskId = UUID.fromString(createdTask.get("id").asString());
		var createdVersion = createdTask.get("version").asLong();

		// Assert - crear
		var location = createResult.getResponse().getHeader("Location");
		assertNotNull(location);
		assertTrue(location.endsWith(TASKS_PATH + "/" + taskId));
		assertEquals("Aprender la API REST", createdTask.get("title").asString());
		assertEquals("PENDING", createdTask.get("status").asString());

		// Arrange - consultar
		var findRequest = get(TASKS_PATH + "/{id}", taskId).with(asOwner());

		// Act y Assert - consultar
		mockMvc.perform(findRequest)
				.andExpect(status().isOk())
				.andExpect(content().contentType(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.id").value(taskId.toString()))
				.andExpect(jsonPath("$.description").value("Recorrer el CRUD completo"))
				.andExpect(jsonPath("$.version").value(createdVersion));

		// Arrange - actualizar
		var updateRequest = """
				{
				  "title": "API REST aprendida",
				  "description": "CRUD actualizado por HTTP",
				  "status": "PENDING"
				}
				""";

		// Act - actualizar
		var updateResult = mockMvc.perform(put(TASKS_PATH + "/{id}", taskId)
					.with(asOwner())
					.header(HttpHeaders.IF_MATCH, "\"" + createdVersion + "\"")
					.contentType(MediaType.APPLICATION_JSON)
					.content(updateRequest))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("API REST aprendida"))
				.andReturn();
		var updatedVersion = objectMapper.readTree(updateResult.getResponse().getContentAsString())
				.get("version")
				.asLong();

		// Assert - actualizar
		assertTrue(updatedVersion > createdVersion);

		// Arrange - cambiar estado
		var statusRequest = """
				{
				  "status": "COMPLETED"
				}
				""";

		// Act y Assert - cambiar estado
		var statusResult = mockMvc.perform(patch(TASKS_PATH + "/{id}/status", taskId)
					.with(asOwner())
					.header(HttpHeaders.IF_MATCH, "\"" + updatedVersion + "\"")
					.contentType(MediaType.APPLICATION_JSON)
					.content(statusRequest))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("COMPLETED"))
				.andExpect(jsonPath("$.version").value(updatedVersion + 1))
				.andExpect(header().string(HttpHeaders.ETAG, "\"" + (updatedVersion + 1) + "\""))
				.andReturn();
		var completedVersion = objectMapper.readTree(statusResult.getResponse().getContentAsString())
				.get("version")
				.asLong();

		// Act y Assert - eliminar
		mockMvc.perform(delete(TASKS_PATH + "/{id}", taskId)
					.with(asOwner())
					.header(HttpHeaders.IF_MATCH, "\"" + completedVersion + "\""))
				.andExpect(status().isNoContent())
				.andExpect(content().string(""));
		mockMvc.perform(get(TASKS_PATH + "/{id}", taskId).with(asOwner()))
				.andExpect(status().isNotFound())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.status").value(404))
				.andExpect(jsonPath("$.instance").value(TASKS_PATH + "/" + taskId));
	}

	@Test
	void shouldFilterAndPaginateTasks() throws Exception {
		// Arrange
		taskService.create(OWNER_ID, "Pendiente uno", "");
		taskService.create(OWNER_ID, "Pendiente dos", "");
		var completedTask = taskService.create(OWNER_ID, "Completada", "");
		taskService.setStatus(OWNER_ID, completedTask.id(), completedTask.version(), TaskStatus.COMPLETED);

		// Act
		var filteredResult = mockMvc.perform(get(TASKS_PATH)
					.with(asOwner())
					.param("status", "COMPLETED")
					.param("page", "0")
					.param("size", "1"));
		var paginatedResult = mockMvc.perform(get(TASKS_PATH)
					.with(asOwner())
					.param("page", "1")
					.param("size", "2"));

		// Assert
		filteredResult
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items", hasSize(1)))
				.andExpect(jsonPath("$.items[0].title").value("Completada"))
				.andExpect(jsonPath("$.items[0].status").value("COMPLETED"))
				.andExpect(jsonPath("$.page").value(0))
				.andExpect(jsonPath("$.size").value(1))
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.totalPages").value(1));
		paginatedResult
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items", hasSize(1)))
				.andExpect(jsonPath("$.page").value(1))
				.andExpect(jsonPath("$.size").value(2))
				.andExpect(jsonPath("$.totalElements").value(3))
				.andExpect(jsonPath("$.totalPages").value(2));
	}

	@Test
	void shouldReturnConflictWhenUpdatingWithStaleVersion() throws Exception {
		// Arrange
		var task = taskService.create(OWNER_ID, "Versión inicial", "");
		taskService.update(OWNER_ID, task.id(), task.version(), "Versión actual", "");
		var staleRequest = """
				{
				  "title": "Versión obsoleta",
				  "description": "",
				  "status": "PENDING"
				}
				""";

		// Act
		var result = mockMvc.perform(put(TASKS_PATH + "/{id}", task.id())
				.with(asOwner())
				.header(HttpHeaders.IF_MATCH, "\"" + task.version() + "\"")
				.contentType(MediaType.APPLICATION_JSON)
				.content(staleRequest));

		// Assert
		result.andExpect(status().isConflict())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.status").value(409))
				.andExpect(jsonPath("$.detail").value(
						"La tarea ha cambiado. Recarga sus datos antes de volver a intentarlo."))
				.andExpect(jsonPath("$.instance").value(TASKS_PATH + "/" + task.id()));
	}

	@Test
	void shouldExposeOpenApiSpecificationAndSwaggerUi() throws Exception {
		// Arrange
		var apiDocsRequest = get("/v3/api-docs/task-manager-v1");
		var swaggerUiRequest = get("/swagger-ui/index.html");

		// Act
		var apiDocsResult = mockMvc.perform(apiDocsRequest);
		var swaggerUiResult = mockMvc.perform(swaggerUiRequest);

		// Assert
		apiDocsResult
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.openapi").isString())
				.andExpect(jsonPath("$.info.title").value("Task Manager API"))
				.andExpect(jsonPath("$['paths']['/api/v1/tasks']").exists())
				.andExpect(jsonPath(
						"$['paths']['/api/v1/tasks/{id}']['put']['responses']['409']['content']['application/problem+json']['schema']['$ref']")
						.value("#/components/schemas/ApiProblem"))
				.andExpect(jsonPath("$['components']['schemas']['ApiProblem']").exists());
		swaggerUiResult
				.andExpect(status().isOk())
				.andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
				.andExpect(content().string(org.hamcrest.Matchers.containsString("Swagger UI")));
	}

	@Test
	void shouldUseProblemDetailsForFrameworkHttpErrors() throws Exception {
		// Arrange
		var unsupportedMediaType = post(TASKS_PATH)
				.with(asOwner())
				.contentType(MediaType.TEXT_PLAIN)
				.content("not-json");
		var methodNotAllowed = post(TASKS_PATH + "/" + UUID.randomUUID())
				.with(asOwner())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{}");
		var notAcceptable = get(TASKS_PATH)
				.with(asOwner())
				.accept(MediaType.APPLICATION_XML);

		// Act
		var unsupportedResult = mockMvc.perform(unsupportedMediaType);
		var methodResult = mockMvc.perform(methodNotAllowed);
		var notAcceptableResult = mockMvc.perform(notAcceptable);

		// Assert
		unsupportedResult
				.andExpect(status().isUnsupportedMediaType())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.status").value(415));
		methodResult
				.andExpect(status().isMethodNotAllowed())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.status").value(405));
		notAcceptableResult
				.andExpect(status().isNotAcceptable())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.status").value(406));
	}

	private RequestPostProcessor asOwner() {
		return jwt().jwt(token -> token.subject(OWNER_ID.toString()));
	}
}
