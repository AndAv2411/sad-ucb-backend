package bo.edu.ucb.saducb.modules.programa.controller;

import bo.edu.ucb.saducb.modules.programa.dto.ProcedimientoRequest;
import bo.edu.ucb.saducb.modules.programa.dto.ProcedimientoResponse;
import bo.edu.ucb.saducb.modules.programa.dto.SugerenciasProcedimientoResponse;
import bo.edu.ucb.saducb.modules.programa.service.ProcedimientoService;
import bo.edu.ucb.saducb.modules.programa.service.SugerenciaProcedimientoService;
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
@Tag(name = "Programa de auditoría", description = "Fase 5.3: procedimientos que responden a los riesgos de 4.3")
@SecurityRequirement(name = "bearerAuth")
public class ProcedimientoController {

	private final ProcedimientoService procedimientoService;
	private final SugerenciaProcedimientoService sugerenciaProcedimientoService;

	public ProcedimientoController(
			ProcedimientoService procedimientoService, SugerenciaProcedimientoService sugerenciaProcedimientoService) {
		this.procedimientoService = procedimientoService;
		this.sugerenciaProcedimientoService = sugerenciaProcedimientoService;
	}

	@GetMapping("/api/v1/fases/{id}/procedimientos")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(summary = "Listar el programa de auditoría (solo 5.3)")
	public List<ProcedimientoResponse> listar(@PathVariable Long id) {
		return procedimientoService.listar(id);
	}

	@PostMapping("/api/v1/fases/{id}/procedimientos")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(
			summary = "Agregar un procedimiento",
			description = "Va en un ciclo (cicloId) o en una cuenta (texto), exactamente uno (V52): sin ninguno, 400 en cicloId; "
					+ "con los dos, 400 en cuenta. riesgoId y cicloId tienen que ser del mismo proyecto (400 si no); responsable es "
					+ "texto (equipo de 2.1 o miembro). Con sugeridoPorIa=true, justificacionAceptacion es obligatoria (al menos 10 "
					+ "caracteres).")
	public ProcedimientoResponse crear(@PathVariable Long id, @Valid @RequestBody ProcedimientoRequest request) {
		return procedimientoService.crear(id, request);
	}

	@PostMapping("/api/v1/fases/{id}/procedimientos/sugerencias-ia")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(
			summary = "Sugerencias de procedimientos con IA (solo 5.3)",
			description = "Punto 2 del candado pedagógico. Propone procedimientos para los riesgos de 4.3 —primero los "
					+ "que no tienen procedimientos, luego por puntuación— SIN GUARDAR NADA. 409 si la matriz de 4.3 "
					+ "está vacía o no hay normas en la base de conocimientos; 503 si la IA no está disponible.")
	public SugerenciasProcedimientoResponse sugerir(
			@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
		return sugerenciaProcedimientoService.sugerir(id, principal.getUsuario().getId());
	}

	@PutMapping("/api/v1/procedimientos/{id}")
	@PreAuthorize("@proyectoSecurity.esMiembroDeProcedimiento(#id, authentication)")
	@Operation(summary = "Editar un procedimiento", description = "Con version: 409 si alguien lo editó mientras tanto.")
	public ProcedimientoResponse actualizar(@PathVariable Long id, @Valid @RequestBody ProcedimientoRequest request) {
		return procedimientoService.actualizar(id, request);
	}

	@DeleteMapping("/api/v1/procedimientos/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("@proyectoSecurity.esMiembroDeProcedimiento(#id, authentication)")
	@Operation(summary = "Borrar un procedimiento")
	public void eliminar(@PathVariable Long id) {
		procedimientoService.eliminar(id);
	}
}
