package org.taskmanager.jlortega.task.presentation.api.v1.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.net.URI;
import java.util.List;

@Schema(name = "ApiProblem", description = "Error HTTP según RFC 9457")
public record ApiProblemResponse(
		URI type,
		String title,
		int status,
		String detail,
		URI instance,
		List<ApiFieldErrorResponse> errors) {
}
