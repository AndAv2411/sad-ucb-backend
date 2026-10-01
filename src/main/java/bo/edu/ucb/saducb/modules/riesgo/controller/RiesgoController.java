package bo.edu.ucb.saducb.modules.riesgo.controller;

import bo.edu.ucb.saducb.modules.riesgo.dto.CeldaMapaCalor;
import bo.edu.ucb.saducb.modules.riesgo.dto.RiesgoRequest;
import bo.edu.ucb.saducb.modules.riesgo.dto.RiesgoResponse;
import bo.edu.ucb.saducb.modules.riesgo.dto.SugerenciasRiesgoResponse;
import bo.edu.ucb.saducb.modules.riesgo.service.RiesgoService;
import bo.edu.ucb.saducb.modules.riesgo.service.SugerenciaRiesgoService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Riesgos", description = "Fase 4.3: matriz de riesgos y mapa de calor")
@SecurityRequirement(name = "bearerAuth")
public class RiesgoController {

	private final RiesgoService riesgoService;
	private final SugerenciaRiesgoService sugerenciaRiesgoService;

	public RiesgoController(RiesgoService riesgoService, SugerenciaRiesgoService sugerenciaRiesgoService) {
		this.riesgoService = riesgoService;
		this.sugerenciaRiesgoService = sugerenciaRiesgoService;
	}

	@GetMapping("/api/v1/fases/{id}/riesgos")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(summary = "Listar los riesgos de una fase")
	public List<RiesgoResponse> listar(@PathVariable Long id) {
		return riesgoService.listar(id);
	}

	@PostMapping("/api/v1/fases/{id}/riesgos")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(summary = "Crear un riesgo", description = "puntuacion se calcula sola (impacto x probabilidad), no se manda en el request.")
	public RiesgoResponse crear(@PathVariable Long id, @Valid @RequestBody RiesgoRequest request) {
		return riesgoService.crear(id, request);
	}

	@PostMapping("/api/v1/fases/{id}/riesgos/sugerencias-ia")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(
			summary = "Sugerencias de riesgos con IA (solo 4.3)",
			description = "Punto 1 del candado pedagógico. Lee el perfil de 1.1 y 1.2 y los cuestionarios de 3.1, los "
					+ "enmascara, consulta a la IA y devuelve sugerencias SIN GUARDAR NADA: la que el usuario acepta "
					+ "entra por POST /fases/{id}/riesgos con sugeridoPorIa=true. Puede tardar alrededor de un minuto "
					+ "con el modelo local. 409 sin normas en la base de conocimientos; 503 si la IA no está "
					+ "disponible. Cada consulta queda en rag_consulta_log, enmascarada.")
	public SugerenciasRiesgoResponse sugerir(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
		return sugerenciaRiesgoService.sugerir(id, principal.getUsuario().getId());
	}

	@GetMapping("/api/v1/fases/{id}/riesgos/mapa-calor")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(
			summary = "Mapa de calor",
			description = "Grilla 5x5 con conteos por celda; el backend no clasifica en bandas de color. `cicloId` "
					+ "(opcional) cuenta solo los riesgos de ese ciclo.")
	public List<CeldaMapaCalor> mapaCalor(@PathVariable Long id, @RequestParam(required = false) Long cicloId) {
		return riesgoService.mapaCalor(id, cicloId);
	}

	@PutMapping("/api/v1/riesgos/{id}")
	@PreAuthorize("@proyectoSecurity.esMiembroDeRiesgo(#id, authentication)")
	@Operation(summary = "Editar un riesgo")
	public RiesgoResponse actualizar(@PathVariable Long id, @Valid @RequestBody RiesgoRequest request) {
		return riesgoService.actualizar(id, request);
	}

	@DeleteMapping("/api/v1/riesgos/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("@proyectoSecurity.esMiembroDeRiesgo(#id, authentication)")
	@Operation(summary = "Borrar un riesgo")
	public void eliminar(@PathVariable Long id) {
		riesgoService.eliminar(id);
	}
}
