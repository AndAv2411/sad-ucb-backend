package bo.edu.ucb.saducb.modules.seguridad.controller;

import bo.edu.ucb.saducb.common.exception.TokenInvalidoException;
import bo.edu.ucb.saducb.modules.seguridad.dto.CambiarPasswordRequest;
import bo.edu.ucb.saducb.modules.seguridad.dto.DefinirPasswordRequest;
import bo.edu.ucb.saducb.modules.seguridad.dto.GoogleLoginRequest;
import bo.edu.ucb.saducb.modules.seguridad.dto.GoogleRegistroRequest;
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

	@PostMapping("/google")
	@Operation(
			summary = "Iniciar sesión con Google",
			description = "Recibe el ID token que Google Identity Services le entregó al navegador (`credential`), lo "
					+ "verifica (firma, emisor, audiencia = nuestro Client ID, vencimiento, correo verificado) y devuelve el "
					+ "mismo par de tokens que /auth/login.\n\n"
					+ "- La cuenta se reconoce por la cuenta de Google. Si todavía no está vinculada pero hay una con ese "
					+ "correo, se vincula sola **solo si el correo es de Google** (Gmail o Google Workspace); si no, **409** "
					+ "«Cuenta existente».\n"
					+ "- Si no hay cuenta: **404** «Cuenta no registrada», con `email` y `nombre` en la respuesta, para "
					+ "preguntar antes de crearla con POST /auth/google/registro.\n"
					+ "- **401** si el token no vale o la cuenta está desactivada; **403** si el dominio no está admitido "
					+ "(sad-ucb.google.dominios-permitidos); **503** si el login con Google no está configurado o Google no "
					+ "responde.")
	public TokenResponse google(@Valid @RequestBody GoogleLoginRequest request) {
		return authService.loginConGoogle(request.credential());
	}

	@PostMapping("/google/registro")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(
			summary = "Crear la cuenta con Google",
			description = "El paso de confirmación tras el 404 de POST /auth/google: crea la cuenta (rol USUARIO, sin "
					+ "contraseña) con el correo verificado por Google y el nombre confirmado, y devuelve el par de tokens. "
					+ "Se reenvía el mismo `credential` (dura una hora). Si la cuenta ya existe, entra a ella en vez de fallar.")
	public TokenResponse googleRegistro(@Valid @RequestBody GoogleRegistroRequest request) {
		return authService.registrarConGoogle(request);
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

	@PostMapping("/definir-password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@SecurityRequirement(name = "bearerAuth")
	@Operation(
			summary = "Definir una contraseña en una cuenta que solo entra con Google",
			description = "En vez de la contraseña actual, que no existe, pide un `credential` de Google recién emitido (hasta "
					+ "10 minutos) y de la misma cuenta de Google vinculada: estar logueado no alcanza. No cierra las demás "
					+ "sesiones. **409** si la cuenta ya tiene contraseña (para eso está /auth/cambiar-password), **401** si "
					+ "la confirmación no es de esa cuenta o no es reciente.")
	public void definirPassword(
			@AuthenticationPrincipal CustomUserDetails principal, @Valid @RequestBody DefinirPasswordRequest request) {
		authService.definirPassword(principal.getUsuario().getId(), request);
	}

	@GetMapping("/me")
	@SecurityRequirement(name = "bearerAuth")
	@Operation(summary = "Perfil del usuario autenticado", description = "Devuelve los datos del usuario dueño del access token enviado.")
	public UsuarioResponse me(@AuthenticationPrincipal CustomUserDetails principal) {
		return UsuarioResponse.desde(principal.getUsuario());
	}
}
