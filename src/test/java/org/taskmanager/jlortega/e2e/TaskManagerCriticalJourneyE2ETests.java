package org.taskmanager.jlortega.e2e;

import org.taskmanager.jlortega.identity.application.port.UserAccountRepository;
import org.taskmanager.jlortega.testing.PostgreSqlIntegrationTest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@ActiveProfiles("test")
class TaskManagerCriticalJourneyE2ETests extends PostgreSqlIntegrationTest {

	private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
	private static final String USERNAME = "demo";
	private static final String PASSWORD = "demo1234";
	private static final String TASK_TITLE = "Validar el recorrido E2E de la API";

	private final RestTestClient restClient;
	private final ObjectMapper objectMapper;
	private final UserAccountRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final JdbcTemplate jdbcTemplate;

	@Autowired
	TaskManagerCriticalJourneyE2ETests(
			RestTestClient restClient,
			ObjectMapper objectMapper,
			UserAccountRepository userRepository,
			PasswordEncoder passwordEncoder,
			JdbcTemplate jdbcTemplate) {
		this.restClient = restClient;
		this.objectMapper = objectMapper;
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.jdbcTemplate = jdbcTemplate;
	}

	@BeforeEach
	void enableTestUser() {
		deleteOwnedData();
		var now = Instant.now();
		var user = userRepository.findById(USER_ID).orElseThrow();
		var enabledUser = user
				.changePassword(passwordEncoder.encode(PASSWORD), now)
				.changeEnabled(true, now);
		userRepository.save(enabledUser);
	}

	@AfterEach
	void cleanTestData() {
		deleteOwnedData();
		jdbcTemplate.update("""
				UPDATE app_users
				SET password_hash = '!',
				    enabled = FALSE,
				    updated_at = CURRENT_TIMESTAMP,
				    version = version + 1
				WHERE id = ?
				""", USER_ID);
	}

	@Test
	void shouldLoginCreateTaskAndReadItThroughTheRealApi() {
		// Arrange
		var loginResponse = restClient.post()
				.uri("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.body("""
						{"username":"%s","password":"%s"}
						""".formatted(USERNAME, PASSWORD))
				.exchange()
				.expectStatus().isOk()
				.expectHeader().valueEquals(HttpHeaders.CACHE_CONTROL, "no-store")
				.expectBody(String.class)
				.returnResult();
		var loginJson = objectMapper.readTree(loginResponse.getResponseBody());
		var accessToken = loginJson.get("accessToken").asString();

		// Act
		var createResponse = restClient.post()
				.uri("/api/v1/tasks")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
				.contentType(MediaType.APPLICATION_JSON)
				.body("""
						{"title":"%s","description":"Creada mediante el contrato REST real"}
						""".formatted(TASK_TITLE))
				.exchange()
				.expectStatus().isCreated()
				.expectBody(String.class)
				.returnResult();
		var createdTask = objectMapper.readTree(createResponse.getResponseBody());
		var taskId = createdTask.get("id").asString();
		var taskResponse = restClient.get()
				.uri("/api/v1/tasks/{id}", taskId)
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
				.exchange()
				.expectStatus().isOk()
				.expectBody(String.class)
				.returnResult();

		// Assert
		assertThat(accessToken).isNotBlank();
		assertThat(createResponse.getResponseHeaders().getLocation())
				.hasPath("/api/v1/tasks/" + taskId);
		var task = objectMapper.readTree(taskResponse.getResponseBody());
		assertThat(task.get("id").asString()).isEqualTo(taskId);
		assertThat(task.get("title").asString()).isEqualTo(TASK_TITLE);
		assertThat(task.get("status").asString()).isEqualTo("PENDING");
	}

	private void deleteOwnedData() {
		jdbcTemplate.update("DELETE FROM refresh_tokens WHERE user_id = ?", USER_ID);
		jdbcTemplate.update("DELETE FROM tasks WHERE owner_id = ?", USER_ID);
	}
}
