package bo.edu.ucb.saducb.modules.asunto.controller;

import bo.edu.ucb.saducb.modules.asunto.dto.AsuntoClaveRequest;
import bo.edu.ucb.saducb.modules.asunto.dto.AsuntoClaveResponse;
import bo.edu.ucb.saducb.modules.asunto.dto.SugerenciasAsuntoClaveResponse;
import bo.edu.ucb.saducb.modules.asunto.service.AsuntoClaveService;
import bo.edu.ucb.saducb.modules.asunto.service.SugerenciaAsuntoClaveService;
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
@Tag(name = "Asuntos clave", description = "Fase 5.1: asuntos clave de auditoría (V53)")
@SecurityRequirement(name = "bearerAuth")
public class AsuntoClaveController {

	private final AsuntoClaveService asuntoClaveService;
	private final SugerenciaAsuntoClaveService sugerenciaAsuntoClaveService;

	public AsuntoClaveController(
			AsuntoClaveService asuntoClaveService, SugerenciaAsuntoClaveService sugerenciaAsuntoClaveService) {
		this.asuntoClaveService = asuntoClaveService;
		this.sugerenciaAsuntoClaveService = sugerenciaAsuntoClaveService;
	}

	@GetMapping("/api/v1/fases/{id}/asuntos-clave")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(summary = "Listar los asuntos clave (solo 5.1)", description = "En el orden en que se escribieron.")
	public List<AsuntoClaveResponse> listar(@PathVariable Long id) {
		return asuntoClaveService.listar(id);
	}

	@PostMapping("/api/v1/fases/{id}/asuntos-clave")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(
			summary = "Agregar un asunto clave (solo 5.1)",
			description = "Body {titulo (obligatorio, ≤200), practicaEmpresa, criterioNormativo, respuestaAuditor (≤5000 "
					+ "cada uno), fuente (≤200)}. Pasa la sub-fase a «En proceso»; con la 5.1 revisada o aprobada, 409. "
					+ "Con sugeridoPorIa=true, justificacionAceptacion es obligatoria (al menos 10 caracteres).")
	public AsuntoClaveResponse crear(@PathVariable Long id, @Valid @RequestBody AsuntoClaveRequest request) {
		return asuntoClaveService.crear(id, request);
	}

	@PostMapping("/api/v1/fases/{id}/asuntos-clave/sugerencias-ia")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(
			summary = "Sugerencias de asuntos clave con IA (solo 5.1)",
			description = "Punto 3 del candado pedagógico (B7c). Propone asuntos clave con sus tres campos a partir del "
					+ "perfil de 1.1 y 1.2, los riesgos de 4.3 y el contexto del proyecto, SIN GUARDAR NADA. 409 sin perfil "
					+ "ni riesgos, o con otra consulta en curso; 503 si la IA no está disponible.")
	public SugerenciasAsuntoClaveResponse sugerir(
			@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
		return sugerenciaAsuntoClaveService.sugerir(id, principal.getUsuario().getId());
	}

	@PutMapping("/api/v1/asuntos-clave/{id}")
	@PreAuthorize("@proyectoSecurity.esMiembroDeAsuntoClave(#id, authentication)")
	@Operation(summary = "Editar un asunto clave", description = "Con version: 409 si alguien lo editó mientras tanto.")
	public AsuntoClaveResponse actualizar(@PathVariable Long id, @Valid @RequestBody AsuntoClaveRequest request) {
		return asuntoClaveService.actualizar(id, request);
	}

	@DeleteMapping("/api/v1/asuntos-clave/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("@proyectoSecurity.esMiembroDeAsuntoClave(#id, authentication)")
	@Operation(summary = "Borrar un asunto clave")
	public void eliminar(@PathVariable Long id) {
		asuntoClaveService.eliminar(id);
	}
}
