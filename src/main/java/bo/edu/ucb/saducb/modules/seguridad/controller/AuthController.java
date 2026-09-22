package bo.edu.ucb.saducb.modules.seguridad.controller;

import bo.edu.ucb.saducb.common.exception.TokenInvalidoException;
import bo.edu.ucb.saducb.modules.seguridad.dto.CambiarPasswordRequest;
import bo.edu.ucb.saducb.modules.seguridad.dto.LoginRequest;
import bo.edu.ucb.saducb.modules.seguridad.dto.RefreshRequest;
import bo.edu.ucb.saducb.modules.seguridad.dto.RegisterRequest;
import bo.edu.ucb.saducb.modules.seguridad.dto.TokenResponse;
import bo.edu.ucb.saducb.modules.seguridad.dto.UsuarioResponse;
import bo.edu.ucb.saducb.modules.seguridad.service.AuthService;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Autenticación", description = "Registro, login y ciclo de vida del JWT (access + refresh token)")
public class AuthController {

	private static final String PREFIJO_BEARER = "Bearer ";

	private final AuthService authService;

	public AuthController(AuthService authService) {
		this.authService = authService;
	}

	@PostMapping("/register")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(
			summary = "Registrar un nuevo usuario",
			description = "Crea un usuario con rol de sistema USUARIO (fijo — no se puede elegir el rol acá; "
					+ "para crear un ADMINISTRADOR u otro usuario con rol específico usar POST /usuarios).")
	public UsuarioResponse register(@Valid @RequestBody RegisterRequest request) {
		return authService.registrar(request);
	}

	@PostMapping("/login")
	@Operation(
			summary = "Iniciar sesión",
			description = "Devuelve un par access token (~30 min) / refresh token (~7 días). "
					+ "Responde 401 si las credenciales son inválidas o el usuario está desactivado.")
	public TokenResponse login(@Valid @RequestBody LoginRequest request) {
		return authService.login(request);
	}

	@PostMapping("/refresh")
	@Operation(
			summary = "Renovar el access token",
			description = "Rota el refresh token: revoca el que se envía y emite un par nuevo. "
					+ "Reusar un refresh token ya rotado responde 401.")
	public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
		return authService.refrescar(request);
	}

	@PostMapping("/logout")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@SecurityRequirement(name = "bearerAuth")
	@Operation(
			summary = "Cerrar sesión",
			description = "Revoca el access token actual **y el refresh token de su mismo par**, los dos en "
					+ "token_revocado: usarlos después de esto responde 401. No hace falta mandar el refresh "
					+ "token, el servidor sabe cuál es.\n\nCierra solo la sesión de este dispositivo: las que la "
					+ "misma persona tenga abiertas en otros siguen funcionando. Para cerrarlas todas de una vez "
					+ "está POST /auth/cambiar-password.")
	public void logout(HttpServletRequest request) {
		String header = request.getHeader("Authorization");
		if (header == null || !header.startsWith(PREFIJO_BEARER)) {
			throw new TokenInvalidoException("Falta el header Authorization con el access token");
		}
		authService.logout(header.substring(PREFIJO_BEARER.length()));
	}

	@PostMapping("/cambiar-password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@SecurityRequirement(name = "bearerAuth")
	@Operation(
			summary = "Cambiar la propia contraseña",
			description = "Cambia la contraseña de la cuenta autenticada (el id sale del token; no es un endpoint "
					+ "de administración, un ADMINISTRADOR no puede cambiar la de otro por acá). Invalida todas las "
					+ "sesiones existentes del usuario: access y refresh tokens emitidos antes del cambio dejan de "
					+ "ser válidos, así que hay que volver a iniciar sesión en cada dispositivo. Responde 401 si "
					+ "passwordActual no coincide, 400 si passwordNueva no cumple la política o es igual a la actual."
					+ "\n\nEs además la única forma de levantar la marca de contraseña temporal: si un ADMINISTRADOR "
					+ "restableció esta contraseña (POST /usuarios/{id}/resetear-password), la cuenta recibe 403 en el "
					+ "resto de la API hasta que se llame acá, con la contraseña temporal como passwordActual.")
	public void cambiarPassword(
			@AuthenticationPrincipal CustomUserDetails principal, @Valid @RequestBody CambiarPasswordRequest request) {
		authService.cambiarPassword(principal.getUsuario().getId(), request);
	}

	@GetMapping("/me")
	@SecurityRequirement(name = "bearerAuth")
	@Operation(summary = "Perfil del usuario autenticado", description = "Devuelve los datos del usuario dueño del access token enviado.")
	public UsuarioResponse me(@AuthenticationPrincipal CustomUserDetails principal) {
		return UsuarioResponse.desde(principal.getUsuario());
	}
}
