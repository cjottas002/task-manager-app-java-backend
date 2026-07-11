package org.taskmanager.jlortega.e2e;

import org.taskmanager.jlortega.identity.application.port.UserAccountRepository;
import org.taskmanager.jlortega.testing.PostgreSqlIntegrationTest;
import org.htmlunit.Page;
import org.htmlunit.WebClient;
import org.htmlunit.html.HtmlButton;
import org.htmlunit.html.HtmlForm;
import org.htmlunit.html.HtmlPage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.client.RestTestClient;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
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
	private static final String TASK_TITLE = "Validar el recorrido E2E real";

	private final RestTestClient restClient;
	private final ObjectMapper objectMapper;
	private final UserAccountRepository userRepository;
	private final PasswordEncoder passwordEncoder;
	private final JdbcTemplate jdbcTemplate;
	private final URI baseUri;

	@Autowired
	TaskManagerCriticalJourneyE2ETests(
			RestTestClient restClient,
			ObjectMapper objectMapper,
			UserAccountRepository userRepository,
			PasswordEncoder passwordEncoder,
			JdbcTemplate jdbcTemplate,
			@LocalServerPort int port) {
		this.restClient = restClient;
		this.objectMapper = objectMapper;
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
		this.jdbcTemplate = jdbcTemplate;
		this.baseUri = URI.create("http://localhost:" + port);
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
	void shouldLoginThroughApiAndReadCurrentUserWithBearerToken() {
		// Arrange
		var loginBody = """
				{"username":"%s","password":"%s"}
				""".formatted(USERNAME, PASSWORD);

		// Act
		var loginResult = restClient.post()
				.uri("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.body(loginBody)
				.exchange()
				.expectStatus().isOk()
				.expectHeader().valueEquals(HttpHeaders.CACHE_CONTROL, "no-store")
				.expectBody(String.class)
				.returnResult();
		var loginResponse = objectMapper.readTree(loginResult.getResponseBody());
		var accessToken = loginResponse.get("accessToken").asString();
		var meResult = restClient.get()
				.uri("/api/v1/auth/me")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
				.exchange()
				.expectStatus().isOk()
				.expectHeader().valueEquals(HttpHeaders.CACHE_CONTROL, "no-store")
				.expectBody(String.class)
				.returnResult();

		// Assert
		assertThat(accessToken).isNotBlank();
		var currentUser = objectMapper.readTree(meResult.getResponseBody());
		assertThat(currentUser.get("id").asString()).isEqualTo(USER_ID.toString());
		assertThat(currentUser.get("username").asString()).isEqualTo(USERNAME);
		assertThat(currentUser.get("role").asString()).isEqualTo("USER");
	}

	@Test
	void shouldLoginAndCreateVisibleTaskThroughRealWebSession() throws Exception {
		// Arrange
		try (var browser = new WebClient()) {
			browser.getOptions().setJavaScriptEnabled(false);
			browser.getOptions().setCssEnabled(false);
			browser.getOptions().setThrowExceptionOnFailingStatusCode(false);
			var loginPage = browser.<HtmlPage>getPage(baseUri.resolve("/login").toURL());
			var loginForm = findFormByClass(loginPage, "login-form");
			assertCsrfToken(loginForm);
			loginForm.getInputByName("username").type(USERNAME);
			loginForm.getInputByName("password").type(PASSWORD);

			// Act - login y comprobación negativa de CSRF
			HtmlPage tasksPage = clickSubmit(loginForm);
			var sessionCookie = browser.getCookieManager().getCookie("JSESSIONID");
			var formWithoutCsrfPage = browser.<HtmlPage>getPage(baseUri.resolve("/tasks/new").toURL());
			var formWithoutCsrf = findFormByClass(formWithoutCsrfPage, "task-form");
			formWithoutCsrf.getInputByName("_csrf").remove();
			formWithoutCsrf.getInputByName("title").type("No debe persistirse");
			formWithoutCsrf.getTextAreaByName("description").type("Petición deliberadamente sin CSRF");
			Page forbiddenPage = clickSubmit(formWithoutCsrf);
			var createPage = browser.<HtmlPage>getPage(baseUri.resolve("/tasks/new").toURL());
			var taskForm = findFormByClass(createPage, "task-form");
			assertCsrfToken(taskForm);
			taskForm.getInputByName("title").type(TASK_TITLE);
			taskForm.getTextAreaByName("description").type("Creada con cookie de sesión y token CSRF reales");
			HtmlPage taskListPage = clickSubmit(taskForm);

			// Assert
			assertThat(tasksPage.getUrl().getPath()).isEqualTo("/tasks");
			assertThat(sessionCookie).isNotNull();
			assertThat(forbiddenPage.getWebResponse().getStatusCode()).isEqualTo(403);
			assertThat(taskListPage.getUrl().getPath()).isEqualTo("/tasks");
			assertThat(taskListPage.asNormalizedText())
					.contains("Tarea creada correctamente")
					.contains(TASK_TITLE)
					.doesNotContain("No debe persistirse");
		}
	}

	private void deleteOwnedData() {
		jdbcTemplate.update("DELETE FROM refresh_tokens WHERE user_id = ?", USER_ID);
		jdbcTemplate.update("DELETE FROM tasks WHERE owner_id = ?", USER_ID);
	}

	private static void assertCsrfToken(HtmlForm form) {
		assertThat(form.getInputByName("_csrf").getValue()).isNotBlank();
	}

	private static HtmlForm findFormByClass(HtmlPage page, String className) {
		HtmlForm form = page.getFirstByXPath(
				"//form[contains(concat(' ', normalize-space(@class), ' '), ' " + className + " ')]");
		assertThat(form).isNotNull();
		return form;
	}

	private static <P extends Page> P clickSubmit(HtmlForm form) throws Exception {
		HtmlButton button = form.getFirstByXPath(".//button[@type='submit']");
		assertThat(button).isNotNull();
		return button.click();
	}
}
