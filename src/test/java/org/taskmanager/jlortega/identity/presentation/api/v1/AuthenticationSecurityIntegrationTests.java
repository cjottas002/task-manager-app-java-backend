package org.taskmanager.jlortega.identity.presentation.api.v1;

import org.taskmanager.jlortega.identity.application.port.UserAccountRepository;
import org.taskmanager.jlortega.identity.domain.UserAccount;
import org.taskmanager.jlortega.identity.domain.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthenticationSecurityIntegrationTests {

	private static final UUID DEMO_USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
	private static final String DEMO_USERNAME = "demo";
	private static final String DEMO_PASSWORD = "demo1234";

	private final MockMvc mockMvc;
	private final ObjectMapper objectMapper;
	private final UserAccountRepository userRepository;
	private final PasswordEncoder passwordEncoder;

	@Autowired
	AuthenticationSecurityIntegrationTests(
			MockMvc mockMvc,
			ObjectMapper objectMapper,
			UserAccountRepository userRepository,
			PasswordEncoder passwordEncoder) {
		this.mockMvc = mockMvc;
		this.objectMapper = objectMapper;
		this.userRepository = userRepository;
		this.passwordEncoder = passwordEncoder;
	}

	@BeforeEach
	void enableDemoUser() {
		var now = Instant.now();
		var demo = userRepository.findById(DEMO_USER_ID).orElseThrow();
		var enabled = demo
				.changePassword(passwordEncoder.encode(DEMO_PASSWORD), now)
				.changeEnabled(true, now);
		userRepository.save(enabled);
	}

	@Test
	void shouldLoginUseJwtAndReturnCurrentUser() throws Exception {
		// Arrange
		var tokens = login(DEMO_USERNAME, DEMO_PASSWORD);

		// Act
		var result = mockMvc.perform(get("/api/v1/auth/me")
				.header(HttpHeaders.AUTHORIZATION, bearer(tokens.accessToken())));

		// Assert
		result.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
				.andExpect(jsonPath("$.id").value(DEMO_USER_ID.toString()))
				.andExpect(jsonPath("$.username").value(DEMO_USERNAME))
				.andExpect(jsonPath("$.role").value("USER"));
	}

	@Test
	void shouldRejectMissingAndInvalidCredentialsWithProblemDetails() throws Exception {
		// Arrange
		var anonymousRequest = get("/api/v1/tasks");
		var invalidLogin = post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"username":"demo","password":"incorrecta"}
						""");

		// Act
		var anonymousResult = mockMvc.perform(anonymousRequest);
		var loginResult = mockMvc.perform(invalidLogin);

		// Assert
		anonymousResult
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
				.andExpect(jsonPath("$.status").value(401));
		loginResult
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(content().string(not(containsString("demo"))))
				.andExpect(content().string(not(containsString("incorrecta"))))
				.andExpect(jsonPath("$.detail").value("No se ha podido autenticar la petición."));
	}

	@Test
	void shouldRotateRefreshTokensAndRejectReuse() throws Exception {
		// Arrange
		var original = login(DEMO_USERNAME, DEMO_PASSWORD);

		// Act
		var rotatedResult = refresh(original.refreshToken())
				.andExpect(status().isOk())
				.andReturn();
		var rotated = readTokens(rotatedResult.getResponse().getContentAsString());
		var reuseResult = refresh(original.refreshToken());
		var rotatedAfterReuseResult = refresh(rotated.refreshToken());

		// Assert
		org.assertj.core.api.Assertions.assertThat(rotated.refreshToken())
				.isNotEqualTo(original.refreshToken());
		reuseResult.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401));
		rotatedAfterReuseResult.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.status").value(401));
	}

	@Test
	void shouldRevokeRefreshTokenOnLogout() throws Exception {
		// Arrange
		var tokens = login(DEMO_USERNAME, DEMO_PASSWORD);

		// Act
		var logoutResult = mockMvc.perform(post("/api/v1/auth/logout")
				.contentType(MediaType.APPLICATION_JSON)
				.content(refreshBody(tokens.refreshToken())));
		var refreshResult = refresh(tokens.refreshToken());

		// Assert
		logoutResult.andExpect(status().isNoContent())
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")));
		refreshResult.andExpect(status().isUnauthorized());
	}

	@Test
	void shouldHideTasksOwnedByAnotherUser() throws Exception {
		// Arrange
		var other = createUser("other", "other-password");
		var ownerTokens = login(DEMO_USERNAME, DEMO_PASSWORD);
		var otherTokens = login(other.username(), "other-password");
		var createResult = mockMvc.perform(post("/api/v1/tasks")
				.header(HttpHeaders.AUTHORIZATION, bearer(ownerTokens.accessToken()))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"title":"Tarea privada","description":"Sólo pertenece a demo"}
						"""))
				.andExpect(status().isCreated())
				.andReturn();
		var taskId = objectMapper.readTree(createResult.getResponse().getContentAsString()).get("id").asString();

		// Act
		var result = mockMvc.perform(get("/api/v1/tasks/{id}", taskId)
				.header(HttpHeaders.AUTHORIZATION, bearer(otherTokens.accessToken())));

		// Assert
		result.andExpect(status().isNotFound())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.status").value(404));
	}

	@Test
	void shouldAuthenticateWebFormWithCsrfAndSession() throws Exception {
		// Arrange
		var loginRequest = post("/login")
				.with(csrf())
				.param("username", DEMO_USERNAME)
				.param("password", DEMO_PASSWORD);

		// Act
		var loginResult = mockMvc.perform(loginRequest)
				.andExpect(status().is3xxRedirection())
				.andExpect(redirectedUrl("/tasks"))
				.andReturn();
		var session = (MockHttpSession) loginResult.getRequest().getSession(false);
		var pageResult = mockMvc.perform(get("/tasks").session(session));

		// Assert
		pageResult.andExpect(status().isOk())
				.andExpect(content().string(containsString("Lista de tareas")))
				.andExpect(content().string(containsString("Cerrar sesión")));
	}

	private TokenValues login(String username, String password) throws Exception {
		var result = mockMvc.perform(post("/api/v1/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"username":"%s","password":"%s"}
						""".formatted(username, password)))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
				.andExpect(jsonPath("$.tokenType").value("Bearer"))
				.andExpect(jsonPath("$.expiresIn").value(greaterThan(0)))
				.andReturn();
		return readTokens(result.getResponse().getContentAsString());
	}

	private org.springframework.test.web.servlet.ResultActions refresh(String refreshToken) throws Exception {
		return mockMvc.perform(post("/api/v1/auth/refresh")
				.contentType(MediaType.APPLICATION_JSON)
				.content(refreshBody(refreshToken)));
	}

	private String refreshBody(String refreshToken) {
		return """
				{"refreshToken":"%s"}
				""".formatted(refreshToken);
	}

	private TokenValues readTokens(String json) {
		JsonNode response = objectMapper.readTree(json);
		return new TokenValues(
				response.get("accessToken").asString(),
				response.get("refreshToken").asString());
	}

	private UserAccount createUser(String username, String rawPassword) {
		var now = Instant.now();
		return userRepository.save(UserAccount.create(
				username,
				passwordEncoder.encode(rawPassword),
				UserRole.USER,
				true,
				now));
	}

	private String bearer(String accessToken) {
		return "Bearer " + accessToken;
	}

	private record TokenValues(String accessToken, String refreshToken) {
	}
}
