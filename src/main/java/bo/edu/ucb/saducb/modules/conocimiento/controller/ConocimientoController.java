package bo.edu.ucb.saducb.modules.conocimiento.controller;

import bo.edu.ucb.saducb.modules.conocimiento.dto.EntornoExternoRequest;
import bo.edu.ucb.saducb.modules.conocimiento.dto.EntornoExternoResponse;
import bo.edu.ucb.saducb.modules.conocimiento.dto.NaturalezaEntidadRequest;
import bo.edu.ucb.saducb.modules.conocimiento.dto.NaturalezaEntidadResponse;
import bo.edu.ucb.saducb.modules.conocimiento.service.EntornoExternoService;
import bo.edu.ucb.saducb.modules.conocimiento.service.NaturalezaEntidadService;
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
@Tag(name = "Conocimiento de la entidad", description = "Fase 1: entorno externo y naturaleza de la entidad")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
public class ConocimientoController {

	private final EntornoExternoService entornoExternoService;
	private final NaturalezaEntidadService naturalezaEntidadService;

	public ConocimientoController(
			EntornoExternoService entornoExternoService, NaturalezaEntidadService naturalezaEntidadService) {
		this.entornoExternoService = entornoExternoService;
		this.naturalezaEntidadService = naturalezaEntidadService;
	}

	@GetMapping("/entorno-externo")
	@Operation(summary = "Ver entorno externo (fase 1.1)", description = "200 con campos en null si todavía no se llenó.")
	public EntornoExternoResponse obtenerEntornoExterno(@PathVariable Long id) {
		return entornoExternoService.obtener(id);
	}

	@PutMapping("/entorno-externo")
	@Operation(
			summary = "Guardar entorno externo",
			description = "Reemplazo completo: la lista de competidores enviada sustituye a la anterior por entero.")
	public EntornoExternoResponse guardarEntornoExterno(
			@PathVariable Long id, @Valid @RequestBody EntornoExternoRequest request) {
		return entornoExternoService.actualizar(id, request);
	}

	@GetMapping("/naturaleza-entidad")
	@Operation(summary = "Ver naturaleza de la entidad (fase 1.2)")
	public NaturalezaEntidadResponse obtenerNaturalezaEntidad(@PathVariable Long id) {
		return naturalezaEntidadService.obtener(id);
	}

	@PutMapping("/naturaleza-entidad")
	@Operation(summary = "Guardar naturaleza de la entidad")
	public NaturalezaEntidadResponse guardarNaturalezaEntidad(
			@PathVariable Long id, @Valid @RequestBody NaturalezaEntidadRequest request) {
		return naturalezaEntidadService.actualizar(id, request);
	}
}
