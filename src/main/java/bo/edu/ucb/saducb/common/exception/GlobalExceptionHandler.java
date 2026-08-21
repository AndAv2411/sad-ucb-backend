package bo.edu.ucb.saducb.common.exception;

import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ProblemDetail manejarValidacion(MethodArgumentNotValidException ex) {
		ProblemDetail problema = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
		problema.setTitle("Error de validación");
		problema.setType(URI.create("https://sad-ucb.ucb.edu.bo/errores/validacion"));
		problema.setDetail(ex.getBindingResult().getFieldErrors().stream()
				.map(error -> error.getField() + ": " + error.getDefaultMessage())
				.reduce((a, b) -> a + "; " + b)
				.orElse("Datos inválidos"));
		return problema;
	}

	@ExceptionHandler(CredencialesInvalidasException.class)
	public ProblemDetail manejarCredencialesInvalidas(CredencialesInvalidasException ex) {
		return problema(HttpStatus.UNAUTHORIZED, "Credenciales inválidas", ex.getMessage());
	}

	@ExceptionHandler(TokenInvalidoException.class)
	public ProblemDetail manejarTokenInvalido(TokenInvalidoException ex) {
		return problema(HttpStatus.UNAUTHORIZED, "Token inválido", ex.getMessage());
	}

	@ExceptionHandler(AccessDeniedException.class)
	public ProblemDetail manejarAccesoDenegado(AccessDeniedException ex) {
		return problema(HttpStatus.FORBIDDEN, "Acceso denegado", "No tienes permisos para esta operación");
	}

	@ExceptionHandler(UsuarioNoEncontradoException.class)
	public ProblemDetail manejarUsuarioNoEncontrado(UsuarioNoEncontradoException ex) {
		return problema(HttpStatus.NOT_FOUND, "Usuario no encontrado", ex.getMessage());
	}

	@ExceptionHandler(EmailYaRegistradoException.class)
	public ProblemDetail manejarEmailDuplicado(EmailYaRegistradoException ex) {
		return problema(HttpStatus.CONFLICT, "Email duplicado", ex.getMessage());
	}

	@ExceptionHandler(ProyectoNoEncontradoException.class)
	public ProblemDetail manejarProyectoNoEncontrado(ProyectoNoEncontradoException ex) {
		return problema(HttpStatus.NOT_FOUND, "Proyecto no encontrado", ex.getMessage());
	}

	@ExceptionHandler(MiembroYaExisteException.class)
	public ProblemDetail manejarMiembroYaExiste(MiembroYaExisteException ex) {
		return problema(HttpStatus.CONFLICT, "Miembro duplicado", ex.getMessage());
	}

	@ExceptionHandler(MiembroNoEncontradoException.class)
	public ProblemDetail manejarMiembroNoEncontrado(MiembroNoEncontradoException ex) {
		return problema(HttpStatus.NOT_FOUND, "Miembro no encontrado", ex.getMessage());
	}

	@ExceptionHandler(FechasInvalidasException.class)
	public ProblemDetail manejarFechasInvalidas(FechasInvalidasException ex) {
		return problema(HttpStatus.BAD_REQUEST, "Fechas inválidas", ex.getMessage());
	}

	@ExceptionHandler(FaseNoEncontradaException.class)
	public ProblemDetail manejarFaseNoEncontrada(FaseNoEncontradaException ex) {
		return problema(HttpStatus.NOT_FOUND, "Fase no encontrada", ex.getMessage());
	}

	@ExceptionHandler(TransicionInvalidaException.class)
	public ProblemDetail manejarTransicionInvalida(TransicionInvalidaException ex) {
		return problema(HttpStatus.CONFLICT, "Transición inválida", ex.getMessage());
	}

	@ExceptionHandler(NotificacionNoEncontradaException.class)
	public ProblemDetail manejarNotificacionNoEncontrada(NotificacionNoEncontradaException ex) {
		return problema(HttpStatus.NOT_FOUND, "Notificación no encontrada", ex.getMessage());
	}

	private ProblemDetail problema(HttpStatus status, String titulo, String detalle) {
		ProblemDetail problema = ProblemDetail.forStatus(status);
		problema.setTitle(titulo);
		problema.setDetail(detalle);
		return problema;
	}
}
