package org.taskmanager.jlortega.identity.presentation.api.v1;

import org.taskmanager.jlortega.identity.application.InvalidAuthenticationException;
import org.taskmanager.jlortega.identity.presentation.api.v1.dto.ApiFieldErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.net.URI;
import java.util.Comparator;
import java.util.List;

@RestControllerAdvice(assignableTypes = AuthenticationRestController.class)
public final class IdentityApiExceptionHandler {

	private static final CacheControl NO_STORE = CacheControl.noStore();

	@ExceptionHandler({AuthenticationException.class, InvalidAuthenticationException.class})
	public ResponseEntity<ProblemDetail> handleInvalidAuthentication(
			RuntimeException exception,
			HttpServletRequest request) {
		return buildResponse(
				HttpStatus.UNAUTHORIZED,
				"urn:task-manager:problem:invalid-authentication",
				"No autorizado",
				"No se ha podido autenticar la petición.",
				request,
				List.of(),
				true);
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ProblemDetail> handleBodyValidation(
			MethodArgumentNotValidException exception,
			HttpServletRequest request) {
		var fieldErrors = exception.getBindingResult().getFieldErrors().stream()
				.map(error -> new ApiFieldErrorResponse(
						error.getField(),
						error.getDefaultMessage() == null ? "Valor inválido" : error.getDefaultMessage()))
				.sorted(Comparator.comparing(ApiFieldErrorResponse::field)
						.thenComparing(ApiFieldErrorResponse::message))
				.toList();

		return buildResponse(
				HttpStatus.BAD_REQUEST,
				"urn:task-manager:problem:validation",
				"Datos no válidos",
				"La petición contiene datos no válidos.",
				request,
				fieldErrors,
				false);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ProblemDetail> handleMalformedBody(
			HttpMessageNotReadableException exception,
			HttpServletRequest request) {
		return buildResponse(
				HttpStatus.BAD_REQUEST,
				"urn:task-manager:problem:invalid-request",
				"Petición no válida",
				"El cuerpo de la petición no tiene un formato válido.",
				request,
				List.of(),
				false);
	}

	private ResponseEntity<ProblemDetail> buildResponse(
			HttpStatus status,
			String type,
			String title,
			String detail,
			HttpServletRequest request,
			List<ApiFieldErrorResponse> fieldErrors,
			boolean includeAuthenticateHeader) {
		var problem = ProblemDetail.forStatusAndDetail(status, detail);
		problem.setType(URI.create(type));
		problem.setTitle(title);
		problem.setInstance(URI.create(request.getRequestURI()));
		if (!fieldErrors.isEmpty()) {
			problem.setProperty("errors", List.copyOf(fieldErrors));
		}

		var response = ResponseEntity.status(status)
				.cacheControl(NO_STORE)
				.contentType(MediaType.APPLICATION_PROBLEM_JSON);
		if (includeAuthenticateHeader) {
			response.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
		}
		return response.body(problem);
	}
}
