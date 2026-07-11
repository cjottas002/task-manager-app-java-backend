package org.taskmanager.jlortega.integration;

import org.taskmanager.jlortega.identity.application.port.RefreshTokenRepository;
import org.taskmanager.jlortega.identity.application.port.UserAccountRepository;
import org.taskmanager.jlortega.identity.domain.RefreshToken;
import org.taskmanager.jlortega.identity.domain.UserAccount;
import org.taskmanager.jlortega.identity.domain.UserRole;
import org.taskmanager.jlortega.identity.infrastructure.persistence.mapper.RefreshTokenEntityMapper;
import org.taskmanager.jlortega.identity.infrastructure.persistence.mapper.UserAccountEntityMapper;
import org.taskmanager.jlortega.identity.infrastructure.persistence.repository.JpaRefreshTokenRepositoryAdapter;
import org.taskmanager.jlortega.identity.infrastructure.persistence.repository.JpaUserAccountRepositoryAdapter;
import org.taskmanager.jlortega.task.application.port.TaskRepository;
import org.taskmanager.jlortega.task.domain.Task;
import org.taskmanager.jlortega.task.infrastructure.persistence.mapper.TaskEntityMapper;
import org.taskmanager.jlortega.task.infrastructure.persistence.repository.JpaTaskRepositoryAdapter;
import org.taskmanager.jlortega.testing.PostgreSqlIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({
			JpaTaskRepositoryAdapter.class,
			TaskEntityMapper.class,
			JpaUserAccountRepositoryAdapter.class,
			UserAccountEntityMapper.class,
			JpaRefreshTokenRepositoryAdapter.class,
			RefreshTokenEntityMapper.class
})
class PostgreSqlMigrationAndRepositoryIntegrationTests extends PostgreSqlIntegrationTest {

	private final JdbcTemplate jdbcTemplate;
	private final TaskRepository taskRepository;
	private final UserAccountRepository userAccountRepository;
	private final RefreshTokenRepository refreshTokenRepository;

	@Autowired
	PostgreSqlMigrationAndRepositoryIntegrationTests(
			JdbcTemplate jdbcTemplate,
			TaskRepository taskRepository,
			UserAccountRepository userAccountRepository,
			RefreshTokenRepository refreshTokenRepository) {
		this.jdbcTemplate = jdbcTemplate;
		this.taskRepository = taskRepository;
		this.userAccountRepository = userAccountRepository;
		this.refreshTokenRepository = refreshTokenRepository;
	}

	@Test
	void shouldApplyAllMigrationsToRealPostgreSql() {
		// Arrange
		var expectedMigrationVersion = "4";
		var expectedOwnershipIndexes = new String[]{
				"ix_tasks_owner_created_at_id",
				"ix_tasks_owner_status_created_at_id"
		};

		// Act
		var databaseVersion = jdbcTemplate.queryForObject("SELECT version()", String.class);
		var migrationVersion = jdbcTemplate.queryForObject("""
				SELECT version
				FROM flyway_schema_history
				WHERE success = TRUE
				ORDER BY installed_rank DESC
				LIMIT 1
				""", String.class);
		var ownerColumnNullable = jdbcTemplate.queryForObject("""
				SELECT is_nullable
				FROM information_schema.columns
				WHERE table_schema = 'public'
				  AND table_name = 'tasks'
				  AND column_name = 'owner_id'
				""", String.class);
		var reservedOwnerCount = jdbcTemplate.queryForObject("""
				SELECT COUNT(*)
				FROM app_users
				WHERE id = CAST('00000000-0000-0000-0000-000000000001' AS UUID)
				  AND enabled = FALSE
				""", Long.class);
		var ownershipIndexes = jdbcTemplate.queryForList("""
				SELECT indexname
				FROM pg_indexes
				WHERE schemaname = 'public'
				  AND tablename = 'tasks'
				  AND indexname IN (
				      'ix_tasks_owner_created_at_id',
				      'ix_tasks_owner_status_created_at_id')
				""", String.class);

		// Assert
		assertThat(POSTGRES.isRunning()).isTrue();
		assertThat(POSTGRES.getDockerImageName()).isEqualTo("postgres:18.3-alpine");
		assertThat(databaseVersion).contains("PostgreSQL 18.3");
		assertThat(migrationVersion).isEqualTo(expectedMigrationVersion);
		assertThat(ownerColumnNullable).isEqualTo("NO");
		assertThat(reservedOwnerCount).isOne();
		assertThat(ownershipIndexes).containsExactlyInAnyOrder(expectedOwnershipIndexes);
	}

	@Test
	void shouldPersistAndIsolateTasksByOwnerInRealPostgreSql() {
		// Arrange
		var now = Instant.parse("2026-07-11T08:00:00Z");
		var firstOwner = createUser("postgres-owner-one", now);
		var secondOwner = createUser("postgres-owner-two", now);
		var firstOwnerTask = taskRepository.create(Task.create(
				firstOwner.id(),
				"Tarea del primer propietario",
				"Persistida en PostgreSQL real",
				now));
		var secondOwnerTask = taskRepository.create(Task.create(
				secondOwner.id(),
				"Tarea del segundo propietario",
				"No debe filtrarse al primero",
				now.plusSeconds(1)));

		// Act
		var firstOwnerPage = taskRepository.findPage(firstOwner.id(), Optional.empty(), 0, 20);
		var foreignTask = taskRepository.findById(firstOwner.id(), secondOwnerTask.id());
		var persistedOwnerId = jdbcTemplate.queryForObject(
				"SELECT owner_id FROM tasks WHERE id = ?",
				UUID.class,
				firstOwnerTask.id());

		// Assert
		assertThat(firstOwnerPage.items()).containsExactly(firstOwnerTask);
		assertThat(firstOwnerPage.totalElements()).isOne();
		assertThat(foreignTask).isEmpty();
		assertThat(persistedOwnerId).isEqualTo(firstOwner.id());
	}

	@Test
	void shouldDeleteExpiredRefreshTokensInBoundedPostgreSqlBatches() {
		// Arrange
		var now = Instant.parse("2026-07-11T09:00:00Z");
		var owner = createUser("refresh-cleanup-owner", now.minusSeconds(7_200));
		var firstExpiredHash = "a".repeat(64);
		var secondExpiredHash = "b".repeat(64);
		var activeHash = "c".repeat(64);
		refreshTokenRepository.save(RefreshToken.issue(
				owner.id(), firstExpiredHash, now.minusSeconds(3_600), now.minusSeconds(7_200)));
		refreshTokenRepository.save(RefreshToken.issue(
				owner.id(), secondExpiredHash, now.minusSeconds(1_800), now.minusSeconds(7_200)));
		refreshTokenRepository.save(RefreshToken.issue(
				owner.id(), activeHash, now.plusSeconds(3_600), now.minusSeconds(60)));

		// Act
		var firstBatch = refreshTokenRepository.deleteExpiredBatchBefore(now, 1);
		var secondBatch = refreshTokenRepository.deleteExpiredBatchBefore(now, 10);

		// Assert
		assertThat(firstBatch).isOne();
		assertThat(secondBatch).isOne();
		assertThat(refreshTokenRepository.findByTokenHash(firstExpiredHash)).isEmpty();
		assertThat(refreshTokenRepository.findByTokenHash(secondExpiredHash)).isEmpty();
		assertThat(refreshTokenRepository.findByTokenHash(activeHash)).isPresent();
	}

	private UserAccount createUser(String username, Instant now) {
		return userAccountRepository.save(UserAccount.create(
				username,
				"{noop}integration-test-only",
				UserRole.USER,
				true,
				now));
	}
}
