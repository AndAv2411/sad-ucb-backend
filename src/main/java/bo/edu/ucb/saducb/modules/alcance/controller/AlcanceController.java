package bo.edu.ucb.saducb.modules.alcance.controller;

import bo.edu.ucb.saducb.modules.alcance.dto.AlcanceObjetivoRequest;
import bo.edu.ucb.saducb.modules.alcance.dto.AlcanceObjetivoResponse;
import bo.edu.ucb.saducb.modules.alcance.dto.TiempoRecursoRequest;
import bo.edu.ucb.saducb.modules.alcance.dto.TiempoRecursoResponse;
import bo.edu.ucb.saducb.modules.alcance.service.AlcanceObjetivoService;
import bo.edu.ucb.saducb.modules.alcance.service.TiempoRecursoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/fases/{id}")
@Tag(name = "Alcance y recursos", description = "Fase 2: alcance y objetivos, tiempo y recursos")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
public class AlcanceController {

	private final AlcanceObjetivoService alcanceObjetivoService;
	private final TiempoRecursoService tiempoRecursoService;

	public AlcanceController(AlcanceObjetivoService alcanceObjetivoService, TiempoRecursoService tiempoRecursoService) {
		this.alcanceObjetivoService = alcanceObjetivoService;
		this.tiempoRecursoService = tiempoRecursoService;
	}

	@GetMapping("/alcance-objetivo")
	@Operation(summary = "Ver alcance y objetivos (fase 2.1)")
	public AlcanceObjetivoResponse obtenerAlcanceObjetivo(@PathVariable Long id) {
		return alcanceObjetivoService.obtener(id);
	}

	@PutMapping("/alcance-objetivo")
	@Operation(
			summary = "Guardar alcance y objetivos",
			description = "Reemplazo completo: la lista de equipo del encargo enviada sustituye a la anterior por entero.")
	public AlcanceObjetivoResponse guardarAlcanceObjetivo(
			@PathVariable Long id, @Valid @RequestBody AlcanceObjetivoRequest request) {
		return alcanceObjetivoService.actualizar(id, request);
	}

	@GetMapping("/tiempo-recurso")
	@Operation(summary = "Ver tiempo y recursos (fase 2.2)")
	public TiempoRecursoResponse obtenerTiempoRecurso(@PathVariable Long id) {
		return tiempoRecursoService.obtener(id);
	}

	@PutMapping("/tiempo-recurso")
	@Operation(
			summary = "Guardar tiempo y recursos",
			description = "Reemplazo completo de sucursales y entregables. Un tipo de entregable repetido en el request responde 400.")
	public TiempoRecursoResponse guardarTiempoRecurso(
			@PathVariable Long id, @Valid @RequestBody TiempoRecursoRequest request) {
		return tiempoRecursoService.actualizar(id, request);
	}
}
