package org.taskmanager.jlortega.identity.presentation.api.v1.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.net.URI;
import java.util.List;

@Schema(name = "IdentityApiProblem", description = "Error HTTP de identidad según RFC 9457")
public record ApiProblemResponse(
		URI type,
		String title,
		int status,
		String detail,
		URI instance,
		List<ApiFieldErrorResponse> errors) {
}
