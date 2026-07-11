package org.taskmanager.jlortega.operations;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.web.ErrorProperties.IncludeAttribute;
import org.springframework.boot.autoconfigure.web.WebProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.web.server.Cookie.SameSite;
import org.springframework.boot.web.server.autoconfigure.ServerProperties;
import org.springframework.boot.web.server.autoconfigure.ServerProperties.ForwardHeadersStrategy;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:task_manager_prod;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
			"spring.datasource.username=sa",
			"spring.datasource.password=",
			"spring.flyway.enabled=true",
		"task-manager.security.jwt.issuer=task-manager-prod-test",
		"task-manager.security.jwt.audience=task-manager-prod-test-api",
		"task-manager.security.jwt.private-key=classpath:application-test.properties",
		"task-manager.security.jwt.public-key=classpath:application-test.properties"
})
@AutoConfigureMockMvc
@ActiveProfiles({"test", "prod"})
class ProductionProfileTests {

	private final MockMvc mockMvc;
	private final WebProperties webProperties;
	private final ServerProperties serverProperties;
	private final Environment environment;

	@Autowired
	ProductionProfileTests(
			MockMvc mockMvc,
			WebProperties webProperties,
			ServerProperties serverProperties,
			Environment environment) {
		this.mockMvc = mockMvc;
		this.webProperties = webProperties;
		this.serverProperties = serverProperties;
		this.environment = environment;
	}

	@Test
	void shouldNotExposeSwaggerInProduction() throws Exception {
		// Arrange
		var apiDocsRequest = get("/v3/api-docs/task-manager-v1");
		var swaggerUiRequest = get("/swagger-ui/index.html");

		// Act
		var apiDocsResult = mockMvc.perform(apiDocsRequest);
		var swaggerUiResult = mockMvc.perform(swaggerUiRequest);

		// Assert
		apiDocsResult.andExpect(status().isNotFound());
		swaggerUiResult.andExpect(status().isNotFound());
	}

	@Test
	void shouldBindProductionErrorCookieAndProxySettings() {
		// Arrange
		var error = webProperties.getError();
		var cookie = serverProperties.getServlet().getSession().getCookie();

		// Act
		var structuredLogFormat = environment.getProperty("logging.structured.format.console");
		var flywayEnabledByDefault = loadProductionProperty("spring.flyway.enabled");

		// Assert
		assertThat(error.getIncludeBindingErrors()).isEqualTo(IncludeAttribute.NEVER);
		assertThat(error.isIncludeException()).isFalse();
		assertThat(error.getIncludeMessage()).isEqualTo(IncludeAttribute.NEVER);
		assertThat(error.getIncludePath()).isEqualTo(IncludeAttribute.NEVER);
		assertThat(error.getIncludeStacktrace()).isEqualTo(IncludeAttribute.NEVER);
		assertThat(error.getWhitelabel().isEnabled()).isFalse();
		assertThat(cookie.getHttpOnly()).isTrue();
		assertThat(cookie.getSecure()).isTrue();
		assertThat(cookie.getSameSite()).isEqualTo(SameSite.LAX);
		assertThat(serverProperties.getForwardHeadersStrategy()).isEqualTo(ForwardHeadersStrategy.FRAMEWORK);
		assertThat(structuredLogFormat).isEqualTo("ecs");
		assertThat(flywayEnabledByDefault).isEqualTo("false");
	}

	private String loadProductionProperty(String key) {
		var properties = new java.util.Properties();
		try (var input = getClass().getResourceAsStream("/application-prod.properties")) {
			if (input == null) {
				throw new IllegalStateException("No se encontró application-prod.properties");
			}
			properties.load(input);
			return properties.getProperty(key);
		} catch (java.io.IOException exception) {
			throw new IllegalStateException("No se pudo leer application-prod.properties", exception);
		}
	}
}
