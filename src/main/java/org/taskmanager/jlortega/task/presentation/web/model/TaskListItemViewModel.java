package org.taskmanager.jlortega.task.presentation.web.model;

import java.util.UUID;

public record TaskListItemViewModel(
		UUID id,
		String reference,
		String title,
		String description,
		String statusLabel,
		boolean completed,
		long version,
		String createdAt,
		String createdAtIso) {
}
