package org.taskmanager.jlortega.task.presentation.api.v1.dto;

import org.taskmanager.jlortega.task.domain.Task;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateTaskRequest(
		@NotBlank(message = "El título es obligatorio")
		@Size(max = Task.MAX_TITLE_LENGTH, message = "El título no puede superar los 150 caracteres")
		String title,
		@Size(max = Task.MAX_DESCRIPTION_LENGTH, message = "La descripción no puede superar los 2.000 caracteres")
		String description) {
}
