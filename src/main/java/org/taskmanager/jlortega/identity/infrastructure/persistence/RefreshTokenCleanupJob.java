package org.taskmanager.jlortega.identity.infrastructure.persistence;

import org.taskmanager.jlortega.identity.application.port.RefreshTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Component
public class RefreshTokenCleanupJob {

	private static final Logger LOGGER = LoggerFactory.getLogger(RefreshTokenCleanupJob.class);

	private final RefreshTokenRepository repository;
	private final Clock clock;
	private final Duration retention;
	private final int batchSize;
	private final int maxBatches;

	public RefreshTokenCleanupJob(
			RefreshTokenRepository repository,
			Clock clock,
			@Value("${task-manager.security.refresh-token-cleanup.retention:7d}") Duration retention,
			@Value("${task-manager.security.refresh-token-cleanup.batch-size:500}") int batchSize,
			@Value("${task-manager.security.refresh-token-cleanup.max-batches:20}") int maxBatches) {
		if (retention.isNegative()) {
			throw new IllegalArgumentException("La retención de refresh tokens no puede ser negativa");
		}
		if (batchSize < 1 || batchSize > 10_000) {
			throw new IllegalArgumentException("El lote de limpieza debe estar entre 1 y 10000");
		}
		if (maxBatches < 1 || maxBatches > 1_000) {
			throw new IllegalArgumentException("El máximo de lotes debe estar entre 1 y 1000");
		}
		this.repository = repository;
		this.clock = clock;
		this.retention = retention;
		this.batchSize = batchSize;
		this.maxBatches = maxBatches;
	}

	@Scheduled(cron = "${task-manager.security.refresh-token-cleanup.cron:0 17 3 * * *}", zone = "UTC")
	public int deleteExpiredTokens() {
		var threshold = Instant.now(clock).minus(retention);
		var totalDeleted = 0;
		for (var batch = 0; batch < maxBatches; batch++) {
			var deleted = repository.deleteExpiredBatchBefore(threshold, batchSize);
			totalDeleted += deleted;
			if (deleted < batchSize) {
				break;
			}
		}
		if (totalDeleted > 0) {
			LOGGER.info("Eliminados {} refresh tokens expirados", totalDeleted);
		}
		return totalDeleted;
	}
}
