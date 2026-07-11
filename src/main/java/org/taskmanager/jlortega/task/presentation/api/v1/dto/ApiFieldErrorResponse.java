package org.taskmanager.jlortega.task.presentation.api.v1.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Detalle de validación asociado a un campo")
public record ApiFieldErrorResponse(
		String field,
		String message) {
}
