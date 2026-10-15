package bo.edu.ucb.saducb.modules.cuestionario.controller;

import bo.edu.ucb.saducb.modules.cuestionario.dto.LlenadoCuestionarioResponse;
import bo.edu.ucb.saducb.modules.cuestionario.dto.ObservacionCuestionarioRequest;
import bo.edu.ucb.saducb.modules.cuestionario.dto.ObservacionCuestionarioResponse;
import bo.edu.ucb.saducb.modules.cuestionario.dto.RespuestaCuestionarioRequest;
import bo.edu.ucb.saducb.modules.cuestionario.dto.RespuestaCuestionarioResponse;
import bo.edu.ucb.saducb.modules.cuestionario.service.CuestionarioLlenadoDocx;
import bo.edu.ucb.saducb.modules.cuestionario.service.LlenadoCuestionarioService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(
		name = "Cuestionario de control interno",
		description = "Preguntas de la 3.1 por ciclo, que revisores y socio aprueban o rechazan con motivo (V48)")
@SecurityRequirement(name = "bearerAuth")
public class LlenadoCuestionarioController {

	private static final MediaType DOCX =
			MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document");

	private final LlenadoCuestionarioService llenadoService;

	public LlenadoCuestionarioController(LlenadoCuestionarioService llenadoService) {
		this.llenadoService = llenadoService;
	}

	@GetMapping("/api/v1/fases/{id}/cuestionario/llenado")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(summary = "Las respuestas y observaciones del llenado del cuestionario de la 3.1 (V62)")
	public LlenadoCuestionarioResponse obtener(@PathVariable Long id) {
		return llenadoService.obtener(id);
	}

	@PutMapping("/api/v1/preguntas-cuestionario/{id}/respuesta")
	@PreAuthorize("@proyectoSecurity.esMiembroDePregunta(#id, authentication)")
	@Operation(
			summary = "Responder una pregunta aprobada (V62)",
			description = "Body {respuesta: SI | NO | NO_APLICA | null}; null la borra. 400 si la pregunta no está "
					+ "aprobada; 409 con la 3.1 revisada o aprobada.")
	public RespuestaCuestionarioResponse responder(
			@PathVariable Long id, @Valid @RequestBody RespuestaCuestionarioRequest request) {
		return llenadoService.responder(id, request);
	}

	@PutMapping("/api/v1/fases/{id}/cuestionario/observaciones")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(
			summary = "Guardar las observaciones de un grupo del cuestionario (V62)",
			description = "Body {cicloId, seccionId, texto, version}; ciclo o sección null: sin ciclo, sin sección. Un texto "
					+ "vacío las borra. 409 «Conflicto de edición» si la versión no es la de ahora.")
	public ObservacionCuestionarioResponse observar(
			@PathVariable Long id, @Valid @RequestBody ObservacionCuestionarioRequest request) {
		return llenadoService.observar(id, request);
	}

	/** Sin {@code produces}: el frontend descarga con {@code Accept: application/json}, y un 406 rompería el botón. */
	@GetMapping("/api/v1/fases/{id}/cuestionario/llenado.docx")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(
			summary = "El cuestionario llenado, en Word (V62)",
			description = "Todos los ciclos, o solo {cicloId}. Solo las preguntas aprobadas, con la numeración de la pantalla.")
	public ResponseEntity<byte[]> descargar(@PathVariable Long id, @RequestParam(required = false) Long cicloId) {
		CuestionarioLlenadoDocx.Archivo archivo = llenadoService.descargar(id, cicloId);
		return ResponseEntity.ok()
				.contentType(DOCX)
				.header(HttpHeaders.CONTENT_DISPOSITION,
						ContentDisposition.attachment().filename(archivo.nombre(), StandardCharsets.UTF_8).build().toString())
				.body(archivo.contenido());
	}
}
