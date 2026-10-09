package bo.edu.ucb.saducb.modules.actividad.controller;

import bo.edu.ucb.saducb.modules.actividad.dto.ActividadProyectoResponse;
import bo.edu.ucb.saducb.modules.actividad.entity.GrupoActividad;
import bo.edu.ucb.saducb.modules.actividad.service.ActividadProyectoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.OffsetDateTime;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** La bitácora del proyecto (V59). Solo lectura: las entradas las escribe el sistema, nunca un cliente. */
@RestController
@Tag(name = "Bitácora del proyecto", description = "Lo que pasó en un proyecto, para su equipo")
@SecurityRequirement(name = "bearerAuth")
public class ActividadProyectoController {

	private final ActividadProyectoService actividadService;

	public ActividadProyectoController(ActividadProyectoService actividadService) {
		this.actividadService = actividadService;
	}

	@GetMapping("/api/v1/proyectos/{id}/actividad")
	@PreAuthorize("@proyectoSecurity.esMiembro(#id, authentication)")
	@Operation(
			summary = "Bitácora del proyecto",
			description = "Paginada, de lo más nuevo a lo más viejo. Cualquier miembro (el administrador, solo a mirar). "
					+ "Filtros opcionales, combinados con AND: `faseId`, `usuarioId` (quién lo hizo), `grupo` (FIRMAS, "
					+ "PREGUNTAS, ARCHIVOS, CICLOS, EQUIPO, IA, MUESTREO, HALLAZGOS) y el rango `desde`/`hasta` en "
					+ "ISO-8601 con zona. `detalle` es un objeto con datos copiados en el momento (ver `TipoActividad`); "
					+ "`reconstruida`: la entrada la armó la migración V59 con lo que la base ya guardaba.")
	public PagedModel<ActividadProyectoResponse> listar(
			@PathVariable Long id,
			@RequestParam(required = false) Long faseId,
			@RequestParam(required = false) Long usuarioId,
			@RequestParam(required = false) GrupoActividad grupo,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime desde,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime hasta,
			// Por id y no por creado_en, como la bitácora del sistema: lo de una misma transacción comparte el instante.
			@PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
		return new PagedModel<>(actividadService.listar(id, faseId, usuarioId, grupo, desde, hasta, pageable));
	}
}
