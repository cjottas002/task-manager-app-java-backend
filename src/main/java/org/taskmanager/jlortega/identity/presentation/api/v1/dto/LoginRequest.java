package org.taskmanager.jlortega.identity.presentation.api.v1.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Credenciales para iniciar sesión")
public record LoginRequest(
		@NotBlank(message = "El usuario es obligatorio")
		@Size(max = 100, message = "El usuario no puede superar los 100 caracteres")
		String username,
		@NotBlank(message = "La contraseña es obligatoria")
		@Size(max = 200, message = "La contraseña no puede superar los 200 caracteres")
		@Schema(format = "password")
		String password) {
}
