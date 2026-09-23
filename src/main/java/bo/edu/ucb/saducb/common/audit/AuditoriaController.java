package bo.edu.ucb.saducb.common.audit;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Lectura de la bitácora del sistema.
 *
 * <p>Es <b>solo lectura</b>, y no por falta de tiempo: una bitácora que se puede editar o borrar
 * desde la propia aplicación no prueba nada. No hay POST, PUT ni DELETE, y las entradas las escribe
 * el sistema (ver {@link Auditable} y {@link AuditoriaService}), nunca un cliente.
 */
@RestController
@RequestMapping("/api/v1/auditoria")
@Tag(name = "Auditoría", description = "Bitácora del sistema — requiere rol ADMINISTRADOR")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class AuditoriaController {

	private final AuditoriaService auditoriaService;

	public AuditoriaController(AuditoriaService auditoriaService) {
		this.auditoriaService = auditoriaService;
	}

	@GetMapping
	@Operation(
			summary = "Listar la bitácora",
			description = "Listado paginado, del más reciente al más antiguo si no se pide otro orden. Todos los "
					+ "filtros son opcionales y se combinan con AND: `usuarioId` (quién hizo la acción), `q` "
					+ "(texto parcial sobre el nombre o el correo del autor, sin distinguir mayúsculas), "
					+ "`soloAdministradores`, `accion`, `proyectoId`, y el rango `desde`/`hasta` en ISO-8601 con "
					+ "zona horaria. Registra acciones sobre fases y proyectos, el borrado de evidencias, y la "
					+ "administración de usuarios (alta, cambio de rol, suspensión y reactivación).\n\n"
					+ "**Ojo con `soloAdministradores`:** filtra por el rol que esas personas tienen **hoy**, no "
					+ "por el que tenían al ejecutar la acción — la bitácora guarda el id del autor, no su rol de "
					+ "entonces. Si a alguien se le dio el rol después, sus acciones anteriores aparecen igual; si "
					+ "se le quitó, dejan de aparecer. Los dos filtros por autor excluyen las filas sin autor.")
	public PagedModel<AuditoriaLogResponse> listar(
			@RequestParam(required = false) Long usuarioId,
			@RequestParam(required = false) String q,
			@RequestParam(defaultValue = "false") boolean soloAdministradores,
			@RequestParam(required = false) String accion,
			@RequestParam(required = false) Long proyectoId,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime desde,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime hasta,
			// Sin este default, Spring pagina sin ORDER BY y la primera página trae lo más ANTIGUO: una
			// bitácora se lee por lo último que pasó, y con miles de filas lo reciente quedaría en la
			// última página. Se ordena por id y no por creado_en porque dos acciones de la misma
			// transacción comparten el instante al microsegundo y el desempate quedaría al azar.
			@PageableDefault(sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
		return new PagedModel<>(
				auditoriaService.listar(usuarioId, q, soloAdministradores, accion, proyectoId, desde, hasta, pageable));
	}

	@GetMapping("/acciones")
	@Operation(
			summary = "Acciones presentes en la bitácora",
			description = "Los valores distintos de `accion` que hay hoy en la tabla, ordenados. Sirve para armar el "
					+ "filtro sin que el cliente tenga que repetir una lista que el backend puede ampliar.")
	public List<String> acciones() {
		return auditoriaService.acciones();
	}
}
