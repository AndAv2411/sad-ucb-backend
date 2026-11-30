package bo.edu.ucb.saducb.modules.cuestionario.controller;

import bo.edu.ucb.saducb.modules.cuestionario.dto.DesdeBancoRequest;
import bo.edu.ucb.saducb.modules.cuestionario.dto.DesdeBancoResponse;
import bo.edu.ucb.saducb.modules.cuestionario.dto.PreguntaCuestionarioRequest;
import bo.edu.ucb.saducb.modules.cuestionario.dto.PreguntaCuestionarioResponse;
import bo.edu.ucb.saducb.modules.cuestionario.dto.RevisarPreguntaRequest;
import bo.edu.ucb.saducb.modules.cuestionario.dto.SugerenciasPreguntaControlResponse;
import bo.edu.ucb.saducb.modules.cuestionario.dto.SugerirPreguntasRequest;
import bo.edu.ucb.saducb.modules.cuestionario.service.PreguntaCuestionarioService;
import bo.edu.ucb.saducb.modules.cuestionario.service.SugerenciaPreguntaControlService;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(
		name = "Cuestionario de control interno",
		description = "Preguntas de la 3.1 por ciclo, que revisores y socio aprueban o rechazan con motivo (V48)")
@SecurityRequirement(name = "bearerAuth")
public class PreguntaCuestionarioController {

	private final PreguntaCuestionarioService preguntaService;
	private final SugerenciaPreguntaControlService sugerenciaService;

	public PreguntaCuestionarioController(
			PreguntaCuestionarioService preguntaService, SugerenciaPreguntaControlService sugerenciaService) {
		this.preguntaService = preguntaService;
		this.sugerenciaService = sugerenciaService;
	}

	@GetMapping("/api/v1/fases/{id}/preguntas-cuestionario")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(summary = "Listar las preguntas del cuestionario de la sub-fase, en el orden en que se escribieron")
	public List<PreguntaCuestionarioResponse> listar(@PathVariable Long id) {
		return preguntaService.listar(id);
	}

	@PostMapping("/api/v1/fases/{id}/preguntas-cuestionario")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(
			summary = "Agregar una pregunta a un ciclo",
			description = "Solo en la 3.1, con un ciclo del proyecto (400 si no). Queda PENDIENTE. Una sugerencia de la IA "
					+ "va con sugeridoPorIa, fuente y justificacionAceptacion (al menos 10 caracteres; 400 si falta). 409 si "
					+ "la sub-fase está revisada o aprobada.")
	public PreguntaCuestionarioResponse crear(@PathVariable Long id, @Valid @RequestBody PreguntaCuestionarioRequest request) {
		return preguntaService.crear(id, request);
	}

	@PostMapping("/api/v1/fases/{id}/preguntas-cuestionario/desde-banco")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(
			summary = "Agregar preguntas del banco a la 3.1",
			description = "Body {cicloId (null: sin ciclo), preguntaIds}. Las copia como pendientes, a nombre de quien las "
					+ "agrega; las que ese destino ya tiene se saltan (omitidas). 400 si alguna ya no está en el banco o el "
					+ "ciclo es de otro proyecto; con la 3.1 revisada o aprobada, 409.")
	public DesdeBancoResponse agregarDesdeBanco(@PathVariable Long id, @Valid @RequestBody DesdeBancoRequest request) {
		return preguntaService.agregarDesdeBanco(id, request);
	}

	@PostMapping("/api/v1/fases/{id}/preguntas-cuestionario/sugerencias-ia")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(
			summary = "Sugerencias de preguntas de control interno con IA (solo 3.1)",
			description = "Body {cicloId} (null: preguntas de la entidad, sin ciclo). Propone preguntas cerradas a partir "
					+ "del perfil de 1.1 y 1.2, el entendimiento del ciclo en 3.2 y el contexto del proyecto, SIN GUARDAR "
					+ "NADA: la que se agrega entra por el alta con sugeridoPorIa y su justificación. Cuenta para el límite "
					+ "de consultas del proyecto. 400 si el ciclo es de otro proyecto; 409 sin perfil ni entendimiento, con "
					+ "la sub-fase revisada o aprobada, con otra consulta en curso o sin consultas disponibles; 503 si la IA "
					+ "no está disponible.")
	public SugerenciasPreguntaControlResponse sugerir(
			@PathVariable Long id,
			@RequestBody(required = false) SugerirPreguntasRequest request,
			@AuthenticationPrincipal CustomUserDetails principal) {
		return sugerenciaService.sugerir(id, request == null ? null : request.cicloId(), principal.getUsuario().getId());
	}

	@PutMapping("/api/v1/preguntas-cuestionario/{id}")
	@PreAuthorize("@proyectoSecurity.esMiembroDePregunta(#id, authentication)")
	@Operation(
			summary = "Editar el texto de una pregunta",
			description = "Si el texto cambia y la pregunta estaba aprobada o rechazada, vuelve a PENDIENTE y se borra la "
					+ "revisión. El ciclo no cambia. 409 «Conflicto de edición» si la versión no coincide.")
	public PreguntaCuestionarioResponse actualizar(
			@PathVariable Long id, @Valid @RequestBody PreguntaCuestionarioRequest request) {
		return preguntaService.actualizar(id, request);
	}

	@DeleteMapping("/api/v1/preguntas-cuestionario/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("@proyectoSecurity.esMiembroDePregunta(#id, authentication)")
	@Operation(summary = "Eliminar una pregunta")
	public void eliminar(@PathVariable Long id) {
		preguntaService.eliminar(id);
	}

	@PostMapping("/api/v1/preguntas-cuestionario/{id}/aprobar")
	@PreAuthorize("@proyectoSecurity.puedeRevisarPregunta(#id, authentication)")
	@Operation(
			summary = "Aprobar una pregunta (gerente, supervisor o socio)",
			description = "Body {version}. También desde RECHAZADA, si se rechazó por error. 409 si la sub-fase está "
					+ "revisada o aprobada, o si la versión no coincide.")
	public PreguntaCuestionarioResponse aprobar(@PathVariable Long id, @Valid @RequestBody RevisarPreguntaRequest request) {
		return preguntaService.aprobar(id, request);
	}

	@PostMapping("/api/v1/preguntas-cuestionario/{id}/rechazar")
	@PreAuthorize("@proyectoSecurity.puedeRevisarPregunta(#id, authentication)")
	@Operation(
			summary = "Rechazar una pregunta con su motivo (gerente, supervisor o socio)",
			description = "Body {motivo, version}; el motivo es obligatorio (400). Avisa a quien la escribió. También desde "
					+ "APROBADA.")
	public PreguntaCuestionarioResponse rechazar(@PathVariable Long id, @Valid @RequestBody RevisarPreguntaRequest request) {
		return preguntaService.rechazar(id, request);
	}
}
