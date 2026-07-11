package org.taskmanager.jlortega.operations;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OperationalSecurityTests {

	private static final String CONTENT_SECURITY_POLICY =
			"default-src 'self'; base-uri 'none'; connect-src 'self'; font-src 'self'; "
					+ "form-action 'none'; frame-ancestors 'none'; img-src 'self' data:; "
					+ "object-src 'none'; script-src 'self'; style-src 'self' 'unsafe-inline'";
	private static final String PERMISSIONS_POLICY =
			"camera=(), geolocation=(), microphone=(), payment=(), usb=()";
	private static final MediaType ACTUATOR_MEDIA_TYPE =
			MediaType.parseMediaType("application/vnd.spring-boot.actuator.v3+json");

	private final MockMvc mockMvc;

	@Autowired
	OperationalSecurityTests(MockMvc mockMvc) {
		this.mockMvc = mockMvc;
	}

	@Test
	void shouldExposeOnlyAnonymousLivenessAndReadinessProbes() throws Exception {
		// Arrange
		var livenessRequest = get("/livez");
		var readinessRequest = get("/readyz");
		var internalHealthRequest = get("/actuator/health").with(user("operator"));

		// Act
		var livenessResult = mockMvc.perform(livenessRequest);
		var readinessResult = mockMvc.perform(readinessRequest);
		var internalHealthResult = mockMvc.perform(internalHealthRequest);

		// Assert
		livenessResult
				.andExpect(status().isOk())
				.andExpect(content().contentType(ACTUATOR_MEDIA_TYPE))
				.andExpect(jsonPath("$.status").value("UP"));
		readinessResult
				.andExpect(status().isOk())
				.andExpect(content().contentType(ACTUATOR_MEDIA_TYPE))
				.andExpect(jsonPath("$.status").value("UP"));
		internalHealthResult.andExpect(status().isForbidden());
	}

	@Test
	void shouldApplyApiSecurityHeaders() throws Exception {
		// Arrange
		var apiRequest = get("/api/v1/tasks");

		// Act
		var apiResult = mockMvc.perform(apiRequest);

		// Assert
		apiResult
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(header().string("Content-Security-Policy", CONTENT_SECURITY_POLICY))
				.andExpect(header().string("Referrer-Policy", "no-referrer"))
				.andExpect(header().string("Permissions-Policy", PERMISSIONS_POLICY))
				.andExpect(header().string("X-Content-Type-Options", "nosniff"))
				.andExpect(header().string("X-Frame-Options", "DENY"))
				.andExpect(header().string("Cache-Control", containsString("no-store")));
	}

	@Test
	void shouldAllowAngularDevelopmentOriginThroughCors() throws Exception {
		// Arrange
		var preflightRequest = options("/api/v1/tasks")
				.header(HttpHeaders.ORIGIN, "http://localhost:4200")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET");

		// Act
		var result = mockMvc.perform(preflightRequest);

		// Assert
		result.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:4200"))
				.andExpect(header().string(
						HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS,
						containsString("GET")));
	}
}
