package org.taskmanager.jlortega.testing;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@Testcontainers
public abstract class PostgreSqlIntegrationTest {

	@Container
	@ServiceConnection
	protected static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
			DockerImageName.parse("postgres:18.3-alpine"))
			.withDatabaseName("task_manager_integration")
			.withUsername("task_manager")
			.withPassword("task_manager");
}
