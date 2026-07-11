package org.taskmanager.jlortega.identity.presentation.api.v1;

import org.taskmanager.jlortega.identity.application.AuthenticationService;
import org.taskmanager.jlortega.identity.application.CurrentUserProvider;
import org.taskmanager.jlortega.identity.presentation.api.v1.dto.CurrentUserResponse;
import org.taskmanager.jlortega.identity.presentation.api.v1.dto.ApiProblemResponse;
import org.taskmanager.jlortega.identity.presentation.api.v1.dto.LoginRequest;
import org.taskmanager.jlortega.identity.presentation.api.v1.dto.LogoutRequest;
import org.taskmanager.jlortega.identity.presentation.api.v1.dto.RefreshTokenRequest;
import org.taskmanager.jlortega.identity.presentation.api.v1.dto.TokenResponse;
import org.taskmanager.jlortega.identity.presentation.api.v1.mapper.IdentityApiMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/v1/auth", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Autenticación", description = "Inicio de sesión, rotación y revocación de tokens")
public final class AuthenticationRestController {

	private static final CacheControl NO_STORE = CacheControl.noStore();

	private final AuthenticationManager authenticationManager;
	private final AuthenticationService authenticationService;
	private final CurrentUserProvider currentUserProvider;
	private final IdentityApiMapper mapper;

	public AuthenticationRestController(
			AuthenticationManager authenticationManager,
			AuthenticationService authenticationService,
			CurrentUserProvider currentUserProvider,
			IdentityApiMapper mapper) {
		this.authenticationManager = authenticationManager;
		this.authenticationService = authenticationService;
		this.currentUserProvider = currentUserProvider;
		this.mapper = mapper;
	}

	@PostMapping(path = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Iniciar sesión", description = "Valida credenciales y entrega un JWT junto a un refresh token")
	@ApiResponses({
			@ApiResponse(
					responseCode = "200",
					description = "Sesión iniciada",
					content = @Content(schema = @Schema(implementation = TokenResponse.class))),
			@ApiResponse(
					responseCode = "400",
					description = "Petición no válida",
					content = @Content(
							mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
							schema = @Schema(implementation = ApiProblemResponse.class))),
			@ApiResponse(
					responseCode = "401",
					description = "Credenciales no válidas",
					content = @Content(
							mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
							schema = @Schema(implementation = ApiProblemResponse.class)))
	})
	public ResponseEntity<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
		var authenticationRequest = UsernamePasswordAuthenticationToken.unauthenticated(
				request.username(),
				request.password());
		var authentication = authenticationManager.authenticate(authenticationRequest);
		var tokenPair = authenticationService.issueForUser(currentUserProvider.requireUserId(authentication));
		return ResponseEntity.ok()
				.cacheControl(NO_STORE)
				.body(mapper.toTokenResponse(tokenPair));
	}

	@PostMapping(path = "/refresh", consumes = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Renovar tokens", description = "Rota el refresh token y emite un nuevo par de tokens")
	@ApiResponses({
			@ApiResponse(
					responseCode = "200",
					description = "Tokens renovados",
					content = @Content(schema = @Schema(implementation = TokenResponse.class))),
			@ApiResponse(
					responseCode = "400",
					description = "Petición no válida",
					content = @Content(
							mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
							schema = @Schema(implementation = ApiProblemResponse.class))),
			@ApiResponse(
					responseCode = "401",
					description = "Refresh token no válido",
					content = @Content(
							mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
							schema = @Schema(implementation = ApiProblemResponse.class)))
	})
	public ResponseEntity<TokenResponse> refresh(@Valid @RequestBody RefreshTokenRequest request) {
		var tokenPair = authenticationService.refresh(request.refreshToken());
		return ResponseEntity.ok()
				.cacheControl(NO_STORE)
				.body(mapper.toTokenResponse(tokenPair));
	}

	@PostMapping(path = "/logout", consumes = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Cerrar sesión", description = "Revoca el refresh token indicado")
	@ApiResponses({
			@ApiResponse(responseCode = "204", description = "Sesión cerrada"),
			@ApiResponse(
					responseCode = "400",
					description = "Petición no válida",
					content = @Content(
							mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
							schema = @Schema(implementation = ApiProblemResponse.class)))
	})
	public ResponseEntity<Void> logout(@Valid @RequestBody LogoutRequest request) {
		authenticationService.logout(request.refreshToken());
		return ResponseEntity.noContent()
				.cacheControl(NO_STORE)
				.build();
	}

	@GetMapping("/me")
	@Operation(summary = "Consultar usuario actual")
	@SecurityRequirement(name = "bearerAuth")
	@ApiResponses({
			@ApiResponse(
					responseCode = "200",
					description = "Usuario autenticado",
					content = @Content(schema = @Schema(implementation = CurrentUserResponse.class))),
			@ApiResponse(
					responseCode = "401",
					description = "No autenticado",
					content = @Content(
							mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE,
							schema = @Schema(implementation = ApiProblemResponse.class)))
	})
	public ResponseEntity<CurrentUserResponse> me() {
		var user = authenticationService.currentUser(currentUserProvider.requireUserId());
		return ResponseEntity.ok()
				.cacheControl(NO_STORE)
				.body(mapper.toCurrentUserResponse(user));
	}
}
