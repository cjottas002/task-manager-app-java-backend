package org.taskmanager.jlortega.identity.presentation.api.v1.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

@Schema(description = "Usuario autenticado actualmente")
public record CurrentUserResponse(
		UUID id,
		String username,
		String role) {
}
