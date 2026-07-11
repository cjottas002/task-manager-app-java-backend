package org.taskmanager.jlortega.identity.presentation.api.v1.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Refresh token que debe revocarse al cerrar sesión")
public record LogoutRequest(
		@NotBlank(message = "El refresh token es obligatorio")
		@Size(max = 512, message = "El refresh token no puede superar los 512 caracteres")
		String refreshToken) {
}
