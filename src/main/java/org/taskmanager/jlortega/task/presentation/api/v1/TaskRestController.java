package org.taskmanager.jlortega.task.presentation.api.v1;

import org.taskmanager.jlortega.identity.application.CurrentUserProvider;
import org.taskmanager.jlortega.task.application.TaskNotFoundException;
import org.taskmanager.jlortega.task.application.TaskService;
import org.taskmanager.jlortega.task.domain.Task;
import org.taskmanager.jlortega.task.presentation.api.v1.dto.UpdateTaskStatusRequest;
import org.taskmanager.jlortega.task.presentation.api.v1.dto.CreateTaskRequest;
import org.taskmanager.jlortega.task.presentation.api.v1.dto.ApiProblemResponse;
import org.taskmanager.jlortega.task.presentation.api.v1.dto.TaskPageResponse;
import org.taskmanager.jlortega.task.presentation.api.v1.dto.TaskResponse;
import org.taskmanager.jlortega.task.presentation.api.v1.dto.TaskStatusRequestValue;
import org.taskmanager.jlortega.task.presentation.api.v1.dto.UpdateTaskRequest;
import org.taskmanager.jlortega.task.presentation.api.v1.mapper.TaskApiMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.MediaType;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.UUID;

@RestController
@RequestMapping(path = "/api/v1/tasks", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Tareas", description = "Operaciones de la versión 1 para gestionar tareas")
@SecurityRequirement(name = "bearerAuth")
public final class TaskRestController {

	private static final int MAX_PAGE_SIZE = 100;

	private final TaskService taskService;
	private final TaskApiMapper mapper;
	private final CurrentUserProvider currentUserProvider;

	public TaskRestController(
			TaskService taskService,
			TaskApiMapper mapper,
			CurrentUserProvider currentUserProvider) {
		this.taskService = taskService;
		this.mapper = mapper;
		this.currentUserProvider = currentUserProvider;
	}

	@GetMapping
	@Operation(summary = "Listar tareas", description = "Devuelve una página ordenada por fecha de creación descendente")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Página de tareas"),
			@ApiResponse(
					responseCode = "400",
					description = "Parámetros no válidos",
					content = @Content(
							mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
							schema = @Schema(implementation = ApiProblemResponse.class)))
	})
	public TaskPageResponse findAll(
			@Parameter(description = "Filtro opcional por estado")
			@RequestParam(required = false) TaskStatusRequestValue status,
			@Parameter(description = "Número de página, empezando en cero")
			@RequestParam(defaultValue = "0") @Min(value = 0, message = "La página no puede ser negativa") int page,
			@Parameter(description = "Elementos por página, entre 1 y 100")
			@RequestParam(defaultValue = "20")
			@Min(value = 1, message = "El tamaño mínimo de página es 1")
			@Max(value = MAX_PAGE_SIZE, message = "El tamaño máximo de página es 100") int size) {
		var ownerId = currentUserProvider.requireUserId();
		var taskPage = status == null
				? taskService.findPage(ownerId, page, size)
				: taskService.findPage(ownerId, mapper.toDomainStatus(status), page, size);
		return mapper.toPageResponse(taskPage);
	}

	@GetMapping("/{id}")
	@Operation(summary = "Obtener una tarea")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Tarea encontrada"),
			@ApiResponse(
					responseCode = "400",
					description = "Identificador no válido",
					content = @Content(
							mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
							schema = @Schema(implementation = ApiProblemResponse.class))),
			@ApiResponse(
					responseCode = "404",
					description = "Tarea no encontrada",
					content = @Content(
							mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
							schema = @Schema(implementation = ApiProblemResponse.class)))
	})
	public ResponseEntity<TaskResponse> findById(@PathVariable UUID id) {
		var ownerId = currentUserProvider.requireUserId();
		var response = mapper.toResponse(findRequired(ownerId, id));
		return ResponseEntity.ok()
				.eTag(toEtag(response.version()))
				.body(response);
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Crear una tarea")
	@ApiResponses({
			@ApiResponse(responseCode = "201", description = "Tarea creada"),
			@ApiResponse(
					responseCode = "400",
					description = "Datos no válidos",
					content = @Content(
							mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
							schema = @Schema(implementation = ApiProblemResponse.class))),
			@ApiResponse(
					responseCode = "415",
					description = "Formato de contenido no soportado",
					content = @Content(
							mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
							schema = @Schema(implementation = ApiProblemResponse.class)))
	})
	public ResponseEntity<TaskResponse> create(@Valid @RequestBody CreateTaskRequest request) {
		var ownerId = currentUserProvider.requireUserId();
		var response = mapper.toResponse(taskService.create(ownerId, request.title(), request.description()));
		var location = ServletUriComponentsBuilder.fromCurrentRequestUri()
				.path("/{id}")
				.buildAndExpand(response.id())
				.toUri();

		return ResponseEntity.created(location)
				.eTag(toEtag(response.version()))
				.body(response);
	}

	@PutMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Actualizar una tarea")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Tarea actualizada"),
			@ApiResponse(
					responseCode = "400",
					description = "Datos no válidos",
					content = @Content(
							mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
							schema = @Schema(implementation = ApiProblemResponse.class))),
			@ApiResponse(
					responseCode = "404",
					description = "Tarea no encontrada",
					content = @Content(
							mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
							schema = @Schema(implementation = ApiProblemResponse.class))),
			@ApiResponse(
					responseCode = "409",
					description = "Conflicto de versión",
					content = @Content(
							mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
							schema = @Schema(implementation = ApiProblemResponse.class)))
	})
	public ResponseEntity<TaskResponse> update(
			@PathVariable UUID id,
			@Parameter(description = "ETag de la versión leída, por ejemplo \"3\"", required = true)
			@RequestHeader(HttpHeaders.IF_MATCH) String ifMatch,
			@Valid @RequestBody UpdateTaskRequest request) {
		var ownerId = currentUserProvider.requireUserId();
		var task = taskService.replace(
				ownerId,
				id,
				parseEtag(ifMatch),
				request.title(),
				request.description(),
				mapper.toDomainStatus(request.status()));
		var response = mapper.toResponse(task);
		return ResponseEntity.ok()
				.eTag(toEtag(response.version()))
				.body(response);
	}

	@PatchMapping(path = "/{id}/status", consumes = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Cambiar el estado de una tarea")
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Estado actualizado"),
			@ApiResponse(
					responseCode = "400",
					description = "Datos no válidos",
					content = @Content(
							mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
							schema = @Schema(implementation = ApiProblemResponse.class))),
			@ApiResponse(
					responseCode = "404",
					description = "Tarea no encontrada",
					content = @Content(
							mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
							schema = @Schema(implementation = ApiProblemResponse.class))),
			@ApiResponse(
					responseCode = "409",
					description = "Conflicto de versión",
					content = @Content(
							mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
							schema = @Schema(implementation = ApiProblemResponse.class)))
	})
	public ResponseEntity<TaskResponse> updateStatus(
			@PathVariable UUID id,
			@Parameter(description = "ETag de la versión leída, por ejemplo \"3\"", required = true)
			@RequestHeader(HttpHeaders.IF_MATCH) String ifMatch,
			@Valid @RequestBody UpdateTaskStatusRequest request) {
		var ownerId = currentUserProvider.requireUserId();
		var status = mapper.toDomainStatus(request.status());
		var response = mapper.toResponse(taskService.setStatus(ownerId, id, parseEtag(ifMatch), status));
		return ResponseEntity.ok()
				.eTag(toEtag(response.version()))
				.body(response);
	}

	@DeleteMapping("/{id}")
	@Operation(summary = "Eliminar una tarea")
	@ApiResponses({
			@ApiResponse(responseCode = "204", description = "Tarea eliminada"),
			@ApiResponse(
					responseCode = "400",
					description = "Identificador o If-Match no válido",
					content = @Content(
							mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
							schema = @Schema(implementation = ApiProblemResponse.class))),
			@ApiResponse(
					responseCode = "404",
					description = "Tarea no encontrada",
					content = @Content(
							mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
							schema = @Schema(implementation = ApiProblemResponse.class))),
			@ApiResponse(
					responseCode = "409",
					description = "Conflicto de versión",
					content = @Content(
							mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
							schema = @Schema(implementation = ApiProblemResponse.class)))
	})
	public ResponseEntity<Void> delete(
			@PathVariable UUID id,
			@Parameter(description = "ETag de la versión leída, por ejemplo \"3\"", required = true)
			@RequestHeader(HttpHeaders.IF_MATCH) String ifMatch) {
		var ownerId = currentUserProvider.requireUserId();
		taskService.delete(ownerId, id, parseEtag(ifMatch));
		return ResponseEntity.noContent().build();
	}

	private static String toEtag(long version) {
		return "\"" + version + "\"";
	}

	private static long parseEtag(String ifMatch) {
		var value = ifMatch.strip();
		if (value.length() < 3 || value.charAt(0) != '"' || value.charAt(value.length() - 1) != '"') {
			throw new InvalidIfMatchException();
		}

		try {
			var version = Long.parseLong(value.substring(1, value.length() - 1));
			if (version < 0) {
				throw new InvalidIfMatchException();
			}
			return version;
		} catch (NumberFormatException exception) {
			throw new InvalidIfMatchException();
		}
	}

	private Task findRequired(UUID ownerId, UUID id) {
		return taskService.findById(ownerId, id)
				.orElseThrow(() -> new TaskNotFoundException(id));
	}
}
