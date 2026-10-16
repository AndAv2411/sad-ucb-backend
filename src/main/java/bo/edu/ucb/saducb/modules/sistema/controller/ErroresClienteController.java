package bo.edu.ucb.saducb.modules.sistema.controller;

import bo.edu.ucb.saducb.modules.sistema.dto.ErrorClienteRequest;
import bo.edu.ucb.saducb.modules.sistema.service.RegistroSistemaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Donde el frontend reporta los errores del navegador (V66). Aparte de {@link SistemaController} porque lo usa
 * cualquier usuario con sesión, no solo el administrador; sin sesión, 401 como todo lo demás.
 */
@RestController
@Tag(name = "Estado del sistema")
@SecurityRequirement(name = "bearerAuth")
public class ErroresClienteController {

	private final RegistroSistemaService registroService;

	public ErroresClienteController(RegistroSistemaService registroService) {
		this.registroService = registroService;
	}

	@PostMapping("/api/v1/sistema/errores-cliente")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(
			summary = "Reportar un error del navegador",
			description = "Body {mensaje, detalle, ruta}: el mensaje del error, su traza (minificada en producción) y la "
					+ "pantalla, sin query string ni hash (se quitan igual). Cualquier usuario con sesión. Con más de 30 "
					+ "reportes en 10 minutos, los siguientes se descartan en silencio (204 igual).")
	public void reportar(
			@Valid @RequestBody ErrorClienteRequest pedido,
			@RequestHeader(value = HttpHeaders.USER_AGENT, required = false) String navegador) {
		registroService.registrarErrorCliente(pedido, navegador);
	}
}
