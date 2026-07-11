package org.taskmanager.jlortega.identity.presentation.api.v1.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(name = "IdentityApiFieldError", description = "Detalle de validación asociado a un campo de identidad")
public record ApiFieldErrorResponse(
		String field,
		String message) {
}
