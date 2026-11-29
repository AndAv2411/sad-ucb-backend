package bo.edu.ucb.saducb.modules.proyecto.controller;

import bo.edu.ucb.saducb.modules.fase.dto.FaseIndiceResponse;
import bo.edu.ucb.saducb.modules.fase.dto.RecordatorioResponse;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.modules.proyecto.dto.DeclaracionIndependenciaRequest;
import bo.edu.ucb.saducb.modules.proyecto.dto.MiembroRequest;
import bo.edu.ucb.saducb.modules.proyecto.dto.MiembroResponse;
import bo.edu.ucb.saducb.modules.proyecto.dto.MiembroRolRequest;
import bo.edu.ucb.saducb.modules.proyecto.dto.ProyectoCreateRequest;
import bo.edu.ucb.saducb.modules.proyecto.dto.ProyectoListItemResponse;
import bo.edu.ucb.saducb.modules.proyecto.dto.ProyectoResponse;
import bo.edu.ucb.saducb.modules.proyecto.dto.ProyectoUpdateRequest;
import bo.edu.ucb.saducb.modules.proyecto.entity.EstadoProyecto;
import bo.edu.ucb.saducb.modules.proyecto.service.ProyectoService;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/proyectos")
@Tag(name = "Proyectos", description = "CRUD de proyectos de auditoría, miembros del equipo y su índice de fases")
@SecurityRequirement(name = "bearerAuth")
public class ProyectoController {

	private final ProyectoService proyectoService;
	private final FaseService faseService;

	public ProyectoController(ProyectoService proyectoService, FaseService faseService) {
		this.proyectoService = proyectoService;
		this.faseService = faseService;
	}

	@GetMapping
	@Operation(
			summary = "Listar proyectos",
			description = "ADMINISTRADOR ve todos los proyectos; cualquier otro usuario solo ve los proyectos donde es "
					+ "miembro (este scoping por membresía nunca se ve afectado por los filtros). `q` (opcional) "
					+ "busca texto parcial, sin distinguir mayúsculas, en nombre o razón social. `estado` (opcional) "
					+ "filtra por EstadoProyecto. `periodo` (opcional) filtra por cohorte exacta (ej. \"2026-1\"), "
					+ "ver GET /proyectos/periodos para poblar el desplegable; el valor reservado "
					+ "`periodo=SIN_PERIODO` trae los proyectos sin cohorte asignada (creados antes de que "
					+ "existiera el campo). Ausentes o vacíos, el listado se comporta igual que sin filtros.")
	public PagedModel<ProyectoListItemResponse> listar(
			@RequestParam(required = false) String q,
			@RequestParam(required = false) EstadoProyecto estado,
			@RequestParam(required = false) String periodo,
			Pageable pageable,
			@AuthenticationPrincipal CustomUserDetails principal) {
		boolean esAdministrador = principal.getUsuario().getRolSistema() == RolSistema.ADMINISTRADOR;
		return new PagedModel<>(proyectoService.listar(
				principal.getUsuario().getId(), esAdministrador, q, estado, periodo, pageable));
	}

	@GetMapping("/periodos")
	@Operation(
			summary = "Listar períodos académicos existentes",
			description = "Valores distintos de `periodo` entre los proyectos visibles para el usuario (mismo "
					+ "autoscoping que el listado: ADMINISTRADOR ve todos, cualquier otro solo los de sus propios "
					+ "proyectos), ordenados descendente (más reciente primero) y sin nulos. Pensado para poblar el "
					+ "desplegable de filtro sin tener que descargar todos los proyectos.")
	public List<String> listarPeriodos(@AuthenticationPrincipal CustomUserDetails principal) {
		boolean esAdministrador = principal.getUsuario().getRolSistema() == RolSistema.ADMINISTRADOR;
		return proyectoService.listarPeriodos(principal.getUsuario().getId(), esAdministrador);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(
			summary = "Crear un proyecto",
			description = "Siembra automáticamente las 12 sub-fases y agrega al creador como miembro con el rol "
					+ "que elija (rolCreador). Los miembros adicionales del equipo van en la lista miembros.")
	public ProyectoResponse crear(
			@Valid @RequestBody ProyectoCreateRequest request, @AuthenticationPrincipal CustomUserDetails principal) {
		return proyectoService.crear(request, principal.getUsuario().getId());
	}

	@GetMapping("/{id}")
	@PreAuthorize("@proyectoSecurity.esMiembro(#id, authentication)")
	@Operation(summary = "Ver un proyecto")
	public ProyectoResponse obtener(@PathVariable Long id) {
		return proyectoService.obtener(id);
	}

	@PutMapping("/{id}")
	@PreAuthorize("@proyectoSecurity.esMiembro(#id, authentication)")
	@Operation(summary = "Editar los datos generales de un proyecto")
	public ProyectoResponse actualizar(@PathVariable Long id, @Valid @RequestBody ProyectoUpdateRequest request) {
		return proyectoService.actualizar(id, request);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	// Única escritura sobre un proyecto que el ADMINISTRADOR conserva sin ser miembro, y por eso va
	// escrita acá en vez de escondida en el pase de ProyectoSecurity: borrar un proyecto es una acción
	// administrativa (limpiar uno creado por error), no trabajo de auditoría. Queda auditada con
	// @Auditable(accion = "PROYECTO_ELIMINADO").
	@PreAuthorize("@proyectoSecurity.esDireccion(#id, authentication) or hasRole('ADMINISTRADOR')")
	@Operation(
			summary = "Borrar un proyecto",
			description = "Borrado físico (cascada a miembros y fases). Solo el grupo Revisor (GERENTE/SUPERVISOR) "
					+ "del proyecto, o ADMINISTRADOR.")
	public void eliminar(@PathVariable Long id) {
		proyectoService.eliminar(id);
	}

	@GetMapping("/{id}/fases")
	@PreAuthorize("@proyectoSecurity.esMiembro(#id, authentication)")
	@Operation(summary = "Índice de fases", description = "Las 12 sub-fases agrupadas por fase padre, con progreso %.")
	public List<FaseIndiceResponse> obtenerFases(@PathVariable Long id) {
		return proyectoService.obtenerFasesIndice(id);
	}

	@PostMapping("/{id}/recordatorio")
	@PreAuthorize("@proyectoSecurity.esDireccion(#id, authentication)")
	@Operation(
			summary = "Recordar al equipo lo que falta preparar",
			description = "Revisores (GERENTE/SUPERVISOR) o SOCIO. Notifica a los operativos del proyecto las sub-fases "
					+ "por iniciar y observadas. Si no hay ninguna, no avisa a nadie y `fasesPendientes` llega vacío.")
	public RecordatorioResponse recordar(
			@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
		return faseService.recordarPendientes(id, principal.getUsuario().getNombre());
	}

	@GetMapping("/{id}/miembros")
	@PreAuthorize("@proyectoSecurity.esMiembro(#id, authentication)")
	@Operation(
			summary = "Listar miembros del proyecto",
			description = "Con la declaración de independencia de cada uno (V71). El texto de la situación informada solo "
					+ "va para el propio miembro, la dirección del proyecto y el administrador.")
	public List<MiembroResponse> listarMiembros(
			@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
		boolean esAdministrador = principal.getUsuario().getRolSistema() == RolSistema.ADMINISTRADOR;
		return proyectoService.listarMiembros(id, principal.getUsuario().getId(), esAdministrador);
	}

	@PutMapping("/{id}/independencia")
	@PreAuthorize("@proyectoSecurity.esMiembro(#id, authentication)")
	@Operation(
			summary = "Declarar la propia independencia en el proyecto (V71)",
			description = "Cualquier miembro, por sí mismo (el administrador sin ser miembro no puede). Body {conSituacion, "
					+ "situacion}: con conSituacion, la situación es obligatoria (400). Se puede volver a declarar; queda la "
					+ "última. No condiciona ninguna firma.")
	public MiembroResponse declararIndependencia(
			@PathVariable Long id,
			@Valid @RequestBody DeclaracionIndependenciaRequest request,
			@AuthenticationPrincipal CustomUserDetails principal) {
		return proyectoService.declararIndependencia(id, principal.getUsuario().getId(), request);
	}

	@PostMapping("/{id}/miembros")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("@proyectoSecurity.esMiembro(#id, authentication)")
	@Operation(
			summary = "Agregar un miembro al proyecto",
			description = "Cualquier miembro, con un rol operativo (SENIOR, JUNIOR). Un rol de dirección (GERENTE, "
					+ "SUPERVISOR, SOCIO) solo lo da la dirección, salvo que el proyecto todavía no tenga dirección: si no, "
					+ "403 «Rol de dirección» (revisión del 2026-11-29).")
	public MiembroResponse agregarMiembro(
			@PathVariable Long id,
			@Valid @RequestBody MiembroRequest request,
			@AuthenticationPrincipal CustomUserDetails principal) {
		return proyectoService.agregarMiembro(id, request, principal.getUsuario().getId());
	}

	@PutMapping("/{id}/miembros/{usuarioId}")
	@PreAuthorize("@proyectoSecurity.esDireccion(#id, authentication)")
	@Operation(
			summary = "Cambiar el rol de un miembro existente",
			description = "Solo un revisor (GERENTE/SUPERVISOR). No puedes cambiar tu propio rol — pídele a otro revisor.")
	public MiembroResponse cambiarRolMiembro(
			@PathVariable Long id,
			@PathVariable Long usuarioId,
			@Valid @RequestBody MiembroRolRequest request,
			@AuthenticationPrincipal CustomUserDetails principal) {
		return proyectoService.cambiarRolMiembro(id, usuarioId, request.rol(), principal.getUsuario().getId());
	}

	@DeleteMapping("/{id}/miembros/{usuarioId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("@proyectoSecurity.esMiembro(#id, authentication)")
	@Operation(
			summary = "Quitar un miembro del proyecto",
			description = "A otro miembro lo quita la dirección (si el proyecto tiene); cada uno puede quitarse a sí mismo. "
					+ "Si no, 403 «Quitar miembros» (revisión del 2026-11-29).")
	public void eliminarMiembro(
			@PathVariable Long id, @PathVariable Long usuarioId, @AuthenticationPrincipal CustomUserDetails principal) {
		proyectoService.eliminarMiembro(id, usuarioId, principal.getUsuario().getId());
	}
}
