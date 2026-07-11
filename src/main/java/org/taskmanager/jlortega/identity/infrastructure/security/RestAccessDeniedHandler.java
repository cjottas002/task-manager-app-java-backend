package org.taskmanager.jlortega.identity.infrastructure.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public final class RestAccessDeniedHandler implements AccessDeniedHandler {

	private final ApiSecurityProblemWriter problemWriter;

	public RestAccessDeniedHandler(ApiSecurityProblemWriter problemWriter) {
		this.problemWriter = problemWriter;
	}

	@Override
	public void handle(
			HttpServletRequest request,
			HttpServletResponse response,
			AccessDeniedException accessDeniedException) throws IOException, ServletException {
		problemWriter.write(
				request,
				response,
				HttpServletResponse.SC_FORBIDDEN,
				"urn:task-manager:problem:forbidden",
				"Acceso denegado",
				"El usuario autenticado no puede realizar esta operación.");
	}
}
