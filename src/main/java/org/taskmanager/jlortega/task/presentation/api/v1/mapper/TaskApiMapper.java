package org.taskmanager.jlortega.task.presentation.api.v1.mapper;

import org.taskmanager.jlortega.task.application.TaskPage;
import org.taskmanager.jlortega.task.domain.Task;
import org.taskmanager.jlortega.task.domain.TaskStatus;
import org.taskmanager.jlortega.task.presentation.api.v1.dto.TaskPageResponse;
import org.taskmanager.jlortega.task.presentation.api.v1.dto.TaskResponse;
import org.taskmanager.jlortega.task.presentation.api.v1.dto.TaskStatusRequestValue;
import org.taskmanager.jlortega.task.presentation.api.v1.dto.TaskStatusResponseValue;
import org.springframework.stereotype.Component;

@Component
public final class TaskApiMapper {

	public TaskResponse toResponse(Task task) {
		return new TaskResponse(
				task.id(),
				task.title(),
				task.description(),
				toResponseStatus(task.status()),
				task.createdAt(),
				task.version());
	}

	public TaskPageResponse toPageResponse(TaskPage page) {
		var items = page.items().stream()
				.map(this::toResponse)
				.toList();
		return new TaskPageResponse(
				items,
				page.page(),
				page.size(),
				page.totalElements(),
				page.totalPages());
	}

	public TaskStatus toDomainStatus(TaskStatusRequestValue status) {
		return switch (status) {
			case PENDING -> TaskStatus.PENDING;
			case COMPLETED -> TaskStatus.COMPLETED;
		};
	}

	private TaskStatusResponseValue toResponseStatus(TaskStatus status) {
		return switch (status) {
			case PENDING -> TaskStatusResponseValue.PENDING;
			case COMPLETED -> TaskStatusResponseValue.COMPLETED;
		};
	}
}
