package org.taskmanager.jlortega.task.presentation.api.v1.dto;

import java.time.Instant;
import java.util.UUID;

public record TaskResponse(
		UUID id,
		String title,
		String description,
		TaskStatusResponseValue status,
		Instant createdAt,
		long version) {
}
