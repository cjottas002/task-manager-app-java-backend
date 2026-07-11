package org.taskmanager.jlortega.operations;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OperationalSecurityTests {

	private static final String API_CONTENT_SECURITY_POLICY =
			"default-src 'none'; base-uri 'none'; frame-ancestors 'none'; form-action 'none'";
	private static final String WEB_CONTENT_SECURITY_POLICY =
			"default-src 'self'; base-uri 'self'; connect-src 'self'; font-src 'self'; "
					+ "form-action 'self'; frame-ancestors 'none'; img-src 'self' data:; "
					+ "object-src 'none'; script-src 'self'; style-src 'self'";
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
	void shouldApplyBrowserAndApiSecurityHeaders() throws Exception {
		// Arrange
		var webRequest = get("/login");
		var apiRequest = get("/api/v1/tasks");

		// Act
		var webResult = mockMvc.perform(webRequest);
		var apiResult = mockMvc.perform(apiRequest);

		// Assert
		webResult
				.andExpect(status().isOk())
				.andExpect(header().string("Content-Security-Policy", WEB_CONTENT_SECURITY_POLICY))
				.andExpect(header().string("Referrer-Policy", "no-referrer"))
				.andExpect(header().string("Permissions-Policy", PERMISSIONS_POLICY))
				.andExpect(header().string("X-Content-Type-Options", "nosniff"))
				.andExpect(header().string("X-Frame-Options", "DENY"));
		apiResult
				.andExpect(status().isUnauthorized())
				.andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
				.andExpect(header().string("Content-Security-Policy", API_CONTENT_SECURITY_POLICY))
				.andExpect(header().string("Referrer-Policy", "no-referrer"))
				.andExpect(header().string("Permissions-Policy", PERMISSIONS_POLICY))
				.andExpect(header().string("X-Content-Type-Options", "nosniff"))
				.andExpect(header().string("X-Frame-Options", "DENY"))
				.andExpect(header().string("Cache-Control", containsString("no-store")));
	}
}
