package org.taskmanager.jlortega.task.presentation.api.v1;

import org.taskmanager.jlortega.task.application.InvalidTaskQueryException;
import org.taskmanager.jlortega.task.application.TaskConflictException;
import org.taskmanager.jlortega.task.application.TaskNotFoundException;
import org.taskmanager.jlortega.task.domain.TaskValidationException;
import org.taskmanager.jlortega.task.presentation.api.v1.dto.ApiFieldErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.net.URI;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@RestControllerAdvice(assignableTypes = TaskRestController.class)
public final class TaskApiExceptionHandler {

	@ExceptionHandler(TaskNotFoundException.class)
	public ResponseEntity<ProblemDetail> handleNotFound(
			TaskNotFoundException exception,
			HttpServletRequest request) {
		return buildResponse(
				HttpStatus.NOT_FOUND,
				"urn:task-manager:problem:task-not-found",
				"Tarea no encontrada",
				exception.getMessage(),
				request,
				List.of());
	}

	@ExceptionHandler({TaskConflictException.class, ObjectOptimisticLockingFailureException.class})
	public ResponseEntity<ProblemDetail> handleConflict(
			RuntimeException exception,
			HttpServletRequest request) {
		return buildResponse(
				HttpStatus.CONFLICT,
				"urn:task-manager:problem:version-conflict",
				"Conflicto de versión",
				"La tarea ha cambiado. Recarga sus datos antes de volver a intentarlo.",
				request,
				List.of());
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
				fieldErrors);
	}

	@ExceptionHandler(HandlerMethodValidationException.class)
	public ResponseEntity<ProblemDetail> handleMethodValidation(
			HandlerMethodValidationException exception,
			HttpServletRequest request) {
		var fieldErrors = exception.getParameterValidationResults().stream()
				.flatMap(result -> result.getResolvableErrors().stream()
						.map(error -> new ApiFieldErrorResponse(
								Optional.ofNullable(result.getMethodParameter().getParameterName())
										.orElse("query"),
								error.getDefaultMessage() == null ? "Valor inválido" : error.getDefaultMessage())))
				.sorted(Comparator.comparing(ApiFieldErrorResponse::field)
						.thenComparing(ApiFieldErrorResponse::message))
				.toList();
		return buildResponse(
				HttpStatus.BAD_REQUEST,
				"urn:task-manager:problem:invalid-parameter",
				"Parámetro no válido",
				"Los parámetros de la petición no son válidos.",
				request,
				fieldErrors);
	}

	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<ProblemDetail> handleConstraintViolation(
			ConstraintViolationException exception,
			HttpServletRequest request) {
		var fieldErrors = exception.getConstraintViolations().stream()
				.map(violation -> new ApiFieldErrorResponse(
						lastPathSegment(violation.getPropertyPath().toString()),
						violation.getMessage()))
				.sorted(Comparator.comparing(ApiFieldErrorResponse::field)
						.thenComparing(ApiFieldErrorResponse::message))
				.toList();
		return buildResponse(
				HttpStatus.BAD_REQUEST,
				"urn:task-manager:problem:invalid-parameter",
				"Parámetro no válido",
				"Los parámetros de la petición no son válidos.",
				request,
				fieldErrors);
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ResponseEntity<ProblemDetail> handleTypeMismatch(
			MethodArgumentTypeMismatchException exception,
			HttpServletRequest request) {
		return buildResponse(
				HttpStatus.BAD_REQUEST,
				"urn:task-manager:problem:invalid-parameter",
				"Parámetro no válido",
				"Uno de los parámetros no tiene un formato válido.",
				request,
				List.of(new ApiFieldErrorResponse(exception.getName(), "Valor no válido")));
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
				List.of());
	}

	@ExceptionHandler({MissingRequestHeaderException.class, InvalidIfMatchException.class})
	public ResponseEntity<ProblemDetail> handleInvalidPrecondition(
			Exception exception,
			HttpServletRequest request) {
		return buildResponse(
				HttpStatus.BAD_REQUEST,
				"urn:task-manager:problem:invalid-precondition",
				"Precondición no válida",
				"La cabecera If-Match es obligatoria y debe contener un ETag de versión válido.",
				request,
				List.of(new ApiFieldErrorResponse("If-Match", "ETag de versión obligatorio")));
	}

	@ExceptionHandler({TaskValidationException.class, InvalidTaskQueryException.class})
	public ResponseEntity<ProblemDetail> handleDomainValidation(
			IllegalArgumentException exception,
			HttpServletRequest request) {
		return buildResponse(
				HttpStatus.BAD_REQUEST,
				"urn:task-manager:problem:validation",
				"Datos no válidos",
				exception.getMessage(),
				request,
				List.of());
	}

	private ResponseEntity<ProblemDetail> buildResponse(
			HttpStatus status,
			String type,
			String title,
			String message,
			HttpServletRequest request,
			List<ApiFieldErrorResponse> fieldErrors) {
		var problem = ProblemDetail.forStatusAndDetail(status, message);
		problem.setType(URI.create(type));
		problem.setTitle(title);
		problem.setInstance(URI.create(request.getRequestURI()));
		if (!fieldErrors.isEmpty()) {
			problem.setProperty("errors", List.copyOf(fieldErrors));
		}
		return ResponseEntity.status(status)
				.contentType(MediaType.APPLICATION_PROBLEM_JSON)
				.body(problem);
	}

	private static String lastPathSegment(String path) {
		var separator = path.lastIndexOf('.');
		return separator < 0 ? path : path.substring(separator + 1);
	}
}
