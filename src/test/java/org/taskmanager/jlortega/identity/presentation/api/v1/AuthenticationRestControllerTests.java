package org.taskmanager.jlortega.identity.presentation.api.v1;

import org.taskmanager.jlortega.identity.application.AuthenticationService;
import org.taskmanager.jlortega.identity.application.CurrentUserProvider;
import org.taskmanager.jlortega.identity.application.InvalidAuthenticationException;
import org.taskmanager.jlortega.identity.application.IssuedTokenPair;
import org.taskmanager.jlortega.identity.domain.UserAccount;
import org.taskmanager.jlortega.identity.domain.UserRole;
import org.taskmanager.jlortega.identity.presentation.api.v1.mapper.IdentityApiMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthenticationRestControllerTests {

	private static final String API_PATH = "/api/v1/auth";
	private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000101");
	private static final Instant NOW = Instant.parse("2026-07-11T07:00:00Z");
	private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

	private AuthenticationManager authenticationManager;
	private AuthenticationService authenticationService;
	private CurrentUserProvider currentUserProvider;
	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		authenticationManager = mock(AuthenticationManager.class);
		authenticationService = mock(AuthenticationService.class);
		currentUserProvider = mock(CurrentUserProvider.class);
		var controller = new AuthenticationRestController(
				authenticationManager,
				authenticationService,
				currentUserProvider,
				new IdentityApiMapper(CLOCK));
		var validator = new LocalValidatorFactoryBean();
		validator.afterPropertiesSet();
		mockMvc = MockMvcBuilders.standaloneSetup(controller)
				.setControllerAdvice(new IdentityApiExceptionHandler())
				.setValidator(validator)
				.build();
	}

	@Test
	void shouldLoginAndReturnNonCacheableTokens() throws Exception {
		// Arrange
		var authenticated = mock(Authentication.class);
		when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authenticated);
		when(currentUserProvider.requireUserId(authenticated)).thenReturn(USER_ID);
		when(authenticationService.issueForUser(USER_ID)).thenReturn(tokenPair());
		var request = post(API_PATH + "/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "username": "learner",
						  "password": "secret"
						}
						""");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
				.andExpect(content().json(tokenJson(), JsonCompareMode.STRICT));
		var authenticationCaptor = ArgumentCaptor.forClass(Authentication.class);
		verify(authenticationManager).authenticate(authenticationCaptor.capture());
		assertThat(authenticationCaptor.getValue().getName()).isEqualTo("learner");
		assertThat(authenticationCaptor.getValue().getCredentials()).isEqualTo("secret");
		verify(authenticationService).issueForUser(USER_ID);
	}

	@Test
	void shouldReturnGenericUnauthorizedProblemForInvalidCredentials() throws Exception {
		// Arrange
		when(authenticationManager.authenticate(any(Authentication.class)))
				.thenThrow(new BadCredentialsException("El usuario no existe"));
		var request = post(API_PATH + "/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "username": "unknown",
						  "password": "wrong"
						}
						""");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isUnauthorized())
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
				.andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.type").value("urn:task-manager:problem:invalid-authentication"))
				.andExpect(jsonPath("$.title").value("No autorizado"))
				.andExpect(jsonPath("$.status").value(401))
				.andExpect(jsonPath("$.detail").value("No se ha podido autenticar la petición."))
				.andExpect(jsonPath("$.instance").value(API_PATH + "/login"))
				.andExpect(content().string(not(containsString("El usuario no existe"))));
		verifyNoInteractions(authenticationService);
	}

	@Test
	void shouldRejectBlankLoginWithoutAuthenticating() throws Exception {
		// Arrange
		var request = post(API_PATH + "/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{
						  "username": " ",
						  "password": " "
						}
						""");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isBadRequest())
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.errors[0].field").value("password"))
				.andExpect(jsonPath("$.errors[1].field").value("username"));
		verifyNoInteractions(authenticationManager, authenticationService);
	}

	@Test
	void shouldRotateRefreshToken() throws Exception {
		// Arrange
		when(authenticationService.refresh("refresh-old")).thenReturn(tokenPair());
		var request = post(API_PATH + "/refresh")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"refreshToken": "refresh-old"}
						""");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
				.andExpect(content().json(tokenJson(), JsonCompareMode.STRICT));
		verify(authenticationService).refresh("refresh-old");
	}

	@Test
	void shouldReturnGenericUnauthorizedProblemForInvalidRefreshToken() throws Exception {
		// Arrange
		when(authenticationService.refresh("refresh-invalid"))
				.thenThrow(new InvalidAuthenticationException());
		var request = post(API_PATH + "/refresh")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"refreshToken": "refresh-invalid"}
						""");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isUnauthorized())
				.andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(jsonPath("$.detail").value("No se ha podido autenticar la petición."));
	}

	@Test
	void shouldRevokeRefreshTokenOnLogout() throws Exception {
		// Arrange
		var request = post(API_PATH + "/logout")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"refreshToken": "refresh-current"}
						""");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isNoContent())
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
				.andExpect(content().string(""));
		verify(authenticationService).logout("refresh-current");
	}

	@Test
	void shouldReturnCurrentUserWithoutSensitiveFields() throws Exception {
		// Arrange
		when(currentUserProvider.requireUserId()).thenReturn(USER_ID);
		when(authenticationService.currentUser(USER_ID)).thenReturn(userAccount());
		var request = get(API_PATH + "/me");

		// Act
		var result = mockMvc.perform(request);

		// Assert
		result.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
				.andExpect(content().json("""
						{
						  "id": "00000000-0000-0000-0000-000000000101",
						  "username": "learner",
						  "role": "USER"
						}
						""", JsonCompareMode.STRICT));
		verify(authenticationService).currentUser(USER_ID);
	}

	private static IssuedTokenPair tokenPair() {
		return new IssuedTokenPair(
				"access-jwt",
				NOW.plusSeconds(900),
				"refresh-new",
				NOW.plusSeconds(2_592_000));
	}

	private static UserAccount userAccount() {
		return new UserAccount(
				USER_ID,
				"learner",
				"{noop}secret",
				UserRole.USER,
				true,
				NOW,
				NOW,
				0);
	}

	private static String tokenJson() {
		return """
				{
				  "accessToken": "access-jwt",
				  "refreshToken": "refresh-new",
				  "tokenType": "Bearer",
				  "expiresIn": 900,
				  "accessTokenExpiresAt": "2026-07-11T07:15:00Z",
				  "refreshTokenExpiresAt": "2026-08-10T07:00:00Z"
				}
				""";
	}
}
