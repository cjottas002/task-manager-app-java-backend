package org.taskmanager.jlortega.task.presentation.api.v1.dto;

import jakarta.validation.constraints.NotNull;

public record UpdateTaskStatusRequest(
		@NotNull(message = "El estado es obligatorio")
		TaskStatusRequestValue status) {
}
