package bo.edu.ucb.saducb.modules.proyecto.service;

import bo.edu.ucb.saducb.common.FechasRazonables;
import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.modules.actividad.entity.TipoActividad;
import bo.edu.ucb.saducb.modules.actividad.service.ActividadProyectoService;
import java.util.HashSet;
import java.util.Set;
import bo.edu.ucb.saducb.common.audit.Auditable;
import bo.edu.ucb.saducb.common.exception.BalanceMinimoRolException;
import bo.edu.ucb.saducb.common.exception.CambioRolPropioException;
import bo.edu.ucb.saducb.common.exception.FechasInvalidasException;
import bo.edu.ucb.saducb.common.exception.MiembroNoEncontradoException;
import bo.edu.ucb.saducb.common.exception.MiembroYaExisteException;
import bo.edu.ucb.saducb.common.exception.ProyectoConFasesAprobadasException;
import bo.edu.ucb.saducb.common.exception.ProyectoNoEncontradoException;
import bo.edu.ucb.saducb.common.exception.UltimoMiembroException;
import bo.edu.ucb.saducb.common.exception.UsuarioNoEncontradoException;
import bo.edu.ucb.saducb.modules.fase.FaseCatalogo;
import bo.edu.ucb.saducb.modules.fase.dto.FaseIndiceResponse;
import bo.edu.ucb.saducb.modules.fase.dto.ProgresoFases;
import bo.edu.ucb.saducb.modules.fase.dto.FaseResumenResponse;
import bo.edu.ucb.saducb.modules.fase.entity.EstadoFase;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.proyecto.dto.DeclaracionIndependenciaRequest;
import bo.edu.ucb.saducb.modules.proyecto.dto.MiembroRequest;
import bo.edu.ucb.saducb.modules.proyecto.dto.MiembroResponse;
import bo.edu.ucb.saducb.modules.proyecto.dto.ProyectoCreateRequest;
import bo.edu.ucb.saducb.modules.proyecto.dto.ProyectoListItemResponse;
import bo.edu.ucb.saducb.modules.proyecto.dto.ProyectoResponse;
import bo.edu.ucb.saducb.modules.proyecto.dto.ProyectoUpdateRequest;
import bo.edu.ucb.saducb.modules.proyecto.entity.EstadoProyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.ProyectoMiembro;
import bo.edu.ucb.saducb.modules.proyecto.entity.RolProyecto;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoMiembroRepository;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoRepository;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import bo.edu.ucb.saducb.security.ProyectoMembresiaCache;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProyectoService {

	private final ProyectoRepository proyectoRepository;
	private final ProyectoMiembroRepository proyectoMiembroRepository;
	private final FaseRepository faseRepository;
	private final UsuarioRepository usuarioRepository;
	private final ProyectoMembresiaCache proyectoMembresiaCache;
	private final ActividadProyectoService actividadService;

	public ProyectoService(
			ProyectoRepository proyectoRepository,
			ProyectoMiembroRepository proyectoMiembroRepository,
			FaseRepository faseRepository,
			UsuarioRepository usuarioRepository,
			ProyectoMembresiaCache proyectoMembresiaCache,
			ActividadProyectoService actividadService) {
		this.proyectoRepository = proyectoRepository;
		this.proyectoMiembroRepository = proyectoMiembroRepository;
		this.faseRepository = faseRepository;
		this.usuarioRepository = usuarioRepository;
		this.proyectoMembresiaCache = proyectoMembresiaCache;
		this.actividadService = actividadService;
	}

	@Transactional
	public ProyectoResponse crear(ProyectoCreateRequest request, Long creadorId) {
		validarFechas(request.fechaInicio(), request.fechaFin());

		Proyecto proyecto = new Proyecto();
		proyecto.setNombre(request.nombre());
		proyecto.setRazonSocial(request.razonSocial());
		proyecto.setFechaInicio(request.fechaInicio());
		proyecto.setFechaFin(request.fechaFin());
		proyecto.setHorasPresupuestadas(request.horasPresupuestadas());
		proyecto.setMoneda(request.moneda());
		proyecto.setPeriodo(request.periodo());
		proyecto.setCreadoPor(creadorId);
		proyecto = proyectoRepository.save(proyecto);
		actividadService.registrar(proyecto.getId(), null, TipoActividad.PROYECTO_CREADO, "nombre", proyecto.getNombre());

		// También se invalida al crear: un "no es miembro" cacheado para este id (alguien pidió el proyecto antes de
		// que existiera) le daría 403 al creador durante un minuto.
		proyectoMiembroRepository.save(new ProyectoMiembro(proyecto.getId(), creadorId, request.rolCreador()));
		proyectoMembresiaCache.invalidar(proyecto.getId(), creadorId);
		if (request.miembros() != null) {
			Set<Long> vistos = new HashSet<>();
			for (MiembroRequest miembro : request.miembros()) {
				if (!vistos.add(miembro.usuarioId())) {
					throw new CampoInvalidoException("miembros", "el usuario " + miembro.usuarioId() + " aparece dos veces");
				}
				if (miembro.usuarioId().equals(creadorId)) {
					continue;
				}
				validarUsuarioExiste(miembro.usuarioId());
				proyectoMiembroRepository.save(new ProyectoMiembro(proyecto.getId(), miembro.usuarioId(), miembro.rol()));
				proyectoMembresiaCache.invalidar(proyecto.getId(), miembro.usuarioId());
				registrarMiembro(proyecto.getId(), TipoActividad.MIEMBRO_AGREGADO, miembro.usuarioId(), "rol", miembro.rol().name());
			}
		}

		for (FaseCatalogo.Definicion definicion : FaseCatalogo.SUB_FASES) {
			faseRepository.save(new Fase(
					proyecto.getId(), definicion.fasePadre(), definicion.codigo(), definicion.nombre(), definicion.orden()));
		}

		return ProyectoResponse.desde(proyecto);
	}

	// Centinela reservado para pedir "los proyectos sin período asignado" (creados antes de que
	// existiera el campo) — periodo=SIN_PERIODO en vez de un booleano aparte, para no agregar un
	// tercer estilo de filtro distinto a la firma del endpoint; ninguna cohorte real puede llamarse
	// así (el formato válido es siempre "AAAA-N").
	public static final String SIN_PERIODO = "SIN_PERIODO";

	public Page<ProyectoListItemResponse> listar(
			Long usuarioId,
			boolean esAdministrador,
			String q,
			EstadoProyecto estado,
			String periodo,
			Pageable pageable) {
		String qNormalizado = (q == null || q.isBlank()) ? null : q.trim();
		String patron = (qNormalizado == null) ? null : "%" + qNormalizado.toLowerCase() + "%";
		boolean sinPeriodo = SIN_PERIODO.equals(periodo);
		String periodoNormalizado =
				(sinPeriodo || periodo == null || periodo.isBlank()) ? null : periodo.trim();
		// Dos consultas separadas, cada una con los mismos filtros — nunca una sola query con el
		// scoping de membresía condicionado a un parámetro que pueda llegar null. Con 2 ramas
		// distintas, un usuario no-administrador siempre pasa por buscarPorMiembro (usuarioId fijo desde
		// el token), sin ninguna forma de que el filtro de texto "se salte" el scoping.
		Page<Proyecto> proyectos = esAdministrador
				? proyectoRepository.buscar(patron, estado, periodoNormalizado, sinPeriodo, pageable)
				: proyectoRepository.buscarPorMiembro(
						usuarioId, patron, estado, periodoNormalizado, sinPeriodo, pageable);
		Map<Long, ProgresoFases> progreso =
				faseRepository.progresoPorProyecto(proyectos.map(Proyecto::getId).getContent());
		Map<Long, List<RolProyecto>> roles =
				proyectoMiembroRepository.rolesPorProyecto(proyectos.map(Proyecto::getId).getContent());
		return proyectos.map(p -> ProyectoListItemResponse.desde(
				p, progreso.get(p.getId()), roles.getOrDefault(p.getId(), List.of())));
	}

	// GET /proyectos/periodos: mismo autoscoping que listar() — ADMINISTRADOR ve todos los períodos
	// existentes, cualquier otro solo los de sus propios proyectos. No es que el valor sea sensible;
	// es para no tener dos criterios de visibilidad conviviendo sobre el mismo recurso (proyecto).
	public List<String> listarPeriodos(Long usuarioId, boolean esAdministrador) {
		return esAdministrador
				? proyectoRepository.listarPeriodosDistintos()
				: proyectoRepository.listarPeriodosDistintosPorMiembro(usuarioId);
	}

	public ProyectoResponse obtener(Long id) {
		return ProyectoResponse.desde(obtenerProyecto(id));
	}

	@Transactional
	public ProyectoResponse actualizar(Long id, ProyectoUpdateRequest request) {
		validarFechas(request.fechaInicio(), request.fechaFin());
		Proyecto proyecto = obtenerProyecto(id);
		proyecto.setNombre(request.nombre());
		proyecto.setRazonSocial(request.razonSocial());
		proyecto.setFechaInicio(request.fechaInicio());
		proyecto.setFechaFin(request.fechaFin());
		proyecto.setHorasPresupuestadas(request.horasPresupuestadas());
		proyecto.setMoneda(request.moneda());
		proyecto.setPeriodo(request.periodo());
		actividadService.registrar(id, null, TipoActividad.PROYECTO_EDITADO, "nombre", proyecto.getNombre());
		return ProyectoResponse.desde(proyecto);
	}

	@Transactional
	@Auditable(accion = "PROYECTO_ELIMINADO")
	public void eliminar(Long id) {
		Proyecto proyecto = obtenerProyecto(id);
		// Trabajo terminado y calificado de un estudiante no se borra. El borrado queda para
		// proyectos creados por error o de prueba, donde ninguna fase llegó a aprobarse.
		if (faseRepository.existsByProyectoIdAndEstado(id, EstadoFase.APROBADO)) {
			throw new ProyectoConFasesAprobadasException(id);
		}
		proyectoRepository.delete(proyecto);
		// @Auditable dispara después de que este método retorna (@AfterReturning) — para entonces el
		// proyecto ya no existe, así que la fila de auditoria_log queda con proyecto_id=null desde el
		// insert (no por el ON DELETE SET NULL de la migración V11, que aplica a filas ya existentes,
		// no a filas nuevas que referencien un id que ya no existe). El id borrado igual queda
		// registrado en el `detalle` JSON del log (capturado desde el parámetro `id` del método).
	}

	/**
	 * El equipo. La situación que alguien informó al declarar su independencia (V71) la ven el propio miembro, la
	 * dirección del proyecto y el administrador; los demás solo ven que hay una.
	 */
	public List<MiembroResponse> listarMiembros(Long proyectoId, Long solicitanteId, boolean esAdministrador) {
		List<ProyectoMiembro> miembros = proyectoMiembroRepository.findByProyectoId(proyectoId);
		Map<Long, Usuario> usuariosPorId = usuarioRepository
				.findAllById(miembros.stream().map(ProyectoMiembro::getUsuarioId).toList())
				.stream()
				.collect(Collectors.toMap(Usuario::getId, Function.identity()));
		boolean direccion = esAdministrador || miembros.stream()
				.anyMatch(m -> m.getUsuarioId().equals(solicitanteId) && m.getRol().esDireccion());
		return miembros.stream()
				.map(m -> {
					Usuario usuario = usuariosPorId.get(m.getUsuarioId());
					boolean verSituacion = direccion || m.getUsuarioId().equals(solicitanteId);
					return MiembroResponse.desde(m, usuario.getNombre(), usuario.getEmail(), verSituacion);
				})
				.toList();
	}

	/**
	 * Quien la manda declara su independencia respecto de la entidad auditada en este proyecto (V71; NIA 220). Puede
	 * volver a declararla si su situación cambia: queda la última. No condiciona ninguna firma.
	 */
	@Transactional
	public MiembroResponse declararIndependencia(Long proyectoId, Long usuarioId, DeclaracionIndependenciaRequest request) {
		ProyectoMiembro miembro = proyectoMiembroRepository
				.findByProyectoIdAndUsuarioId(proyectoId, usuarioId)
				.orElseThrow(() -> new MiembroNoEncontradoException(usuarioId, proyectoId));
		String situacion = request.situacion() == null ? "" : request.situacion().strip();
		if (request.conSituacion() && situacion.isEmpty()) {
			throw new CampoInvalidoException("situacion", "describe la situación que podría afectar tu independencia");
		}
		miembro.setIndependenciaDeclaradaEn(OffsetDateTime.now());
		miembro.setIndependenciaSituacion(request.conSituacion() ? situacion : null);
		registrarMiembro(proyectoId, TipoActividad.INDEPENDENCIA_DECLARADA, usuarioId,
				"conSituacion", request.conSituacion());
		Usuario usuario = usuarioRepository.findById(usuarioId).orElseThrow();
		return MiembroResponse.desde(miembro, usuario.getNombre(), usuario.getEmail(), true);
	}

	@Transactional
	public MiembroResponse agregarMiembro(Long proyectoId, MiembroRequest request, Long solicitanteId) {
		obtenerProyecto(proyectoId);
		validarUsuarioExiste(request.usuarioId());
		if (proyectoMiembroRepository.existsByProyectoIdAndUsuarioId(proyectoId, request.usuarioId())) {
			throw new MiembroYaExisteException(request.usuarioId(), proyectoId);
		}
		ReglasDeMiembros.validarRolOtorgable(
				proyectoMiembroRepository.findByProyectoId(proyectoId), solicitanteId, request.rol());
		ProyectoMiembro miembro =
				proyectoMiembroRepository.save(new ProyectoMiembro(proyectoId, request.usuarioId(), request.rol()));
		proyectoMembresiaCache.invalidar(proyectoId, request.usuarioId());
		Usuario usuario = usuarioRepository.findById(request.usuarioId()).orElseThrow();
		actividadService.registrar(proyectoId, null, TipoActividad.MIEMBRO_AGREGADO,
				"nombre", usuario.getNombre(), "rol", request.rol().name());
		// Recién agregado no declaró nada todavía: no hay situación que mostrar.
		return MiembroResponse.desde(miembro, usuario.getNombre(), usuario.getEmail(), false);
	}

	@Transactional
	public MiembroResponse cambiarRolMiembro(Long proyectoId, Long usuarioId, RolProyecto nuevoRol, Long solicitanteId) {
		if (usuarioId.equals(solicitanteId)) {
			throw new CambioRolPropioException(proyectoId);
		}
		ProyectoMiembro miembro = proyectoMiembroRepository
				.findByProyectoIdAndUsuarioId(proyectoId, usuarioId)
				.orElseThrow(() -> new MiembroNoEncontradoException(usuarioId, proyectoId));
		validarBalanceMinimo(proyectoId, usuarioId, miembro.getRol(), nuevoRol);
		RolProyecto antes = miembro.getRol();
		miembro.setRol(nuevoRol);
		if (antes != nuevoRol) {
			registrarMiembro(proyectoId, TipoActividad.MIEMBRO_ROL_CAMBIADO, usuarioId, "de", antes.name(), "a", nuevoRol.name());
		}
		proyectoMembresiaCache.invalidar(proyectoId, usuarioId);
		Usuario usuario = usuarioRepository.findById(usuarioId).orElseThrow();
		// Cambiar roles es de la dirección, que ve la situación.
		return MiembroResponse.desde(miembro, usuario.getNombre(), usuario.getEmail(), true);
	}

	@Transactional
	public void eliminarMiembro(Long proyectoId, Long usuarioId, Long solicitanteId) {
		ProyectoMiembro miembro = proyectoMiembroRepository
				.findByProyectoIdAndUsuarioId(proyectoId, usuarioId)
				.orElseThrow(() -> new MiembroNoEncontradoException(usuarioId, proyectoId));
		java.util.List<ProyectoMiembro> miembros = proyectoMiembroRepository.findByProyectoId(proyectoId);
		ReglasDeMiembros.validarQuitar(miembros, solicitanteId, usuarioId);
		if (miembros.size() <= 1) {
			throw new UltimoMiembroException(proyectoId);
		}
		validarBalanceMinimo(proyectoId, usuarioId, miembro.getRol(), null);
		registrarMiembro(proyectoId, TipoActividad.MIEMBRO_QUITADO, usuarioId, "rol", miembro.getRol().name());
		proyectoMiembroRepository.delete(miembro);
		proyectoMembresiaCache.invalidar(proyectoId, usuarioId);
	}

	/** En la bitácora del proyecto (V59), con el nombre de la persona, nunca su correo. */
	private void registrarMiembro(Long proyectoId, TipoActividad tipo, Long usuarioId, Object... pares) {
		String nombre = usuarioRepository.findById(usuarioId).map(Usuario::getNombre).orElse(null);
		Object[] todos = new Object[pares.length + 2];
		todos[0] = "nombre";
		todos[1] = nombre;
		System.arraycopy(pares, 0, todos, 2, pares.length);
		actividadService.registrar(proyectoId, null, tipo, todos);
	}

	/**
	 * No deja que se quite/degrade al último miembro que puede revisar (GERENTE, SUPERVISOR o SOCIO): sin ninguno, nadie
	 * puede revisar sus sub-fases (ver {@code ProyectoSecurity.puedeRevisarFase}). Hasta que el socio pudo revisar
	 * (2026-09-30) se protegía solo al último gerente o supervisor; ahora un socio basta, y por lo mismo el socio
	 * pasa a estar protegido cuando es el único que puede revisar. No se exige nada de esto en la creación
	 * del proyecto: un proyecto puede arrancar con un solo miembro y balancearse después por invitación (ver módulo
	 * {@code invitacion}) — este guard solo protege un balance que el proyecto ya llegó a tener.
	 *
	 * <p>Hasta V37 protegía también al último operativo (SENIOR/JUNIOR), porque solo ellos preparaban. Desde que
	 * cualquier miembro elabora (pedido de auditoría, 2026-09-30) esa regla ya no protegía nada. Que falte el socio
	 * (nadie aprueba) no se impide: el proyecto puede no tenerlo todavía, y el listado lo avisa ({@code faltaSocio}).
	 */
	private void validarBalanceMinimo(Long proyectoId, Long usuarioIdAfectado, RolProyecto rolAnterior, RolProyecto rolNuevo) {
		boolean dejabaDeRevisar = rolAnterior.puedeRevisar() && (rolNuevo == null || !rolNuevo.puedeRevisar());
		if (!dejabaDeRevisar) {
			return;
		}
		boolean quedaOtro = proyectoMiembroRepository.findByProyectoId(proyectoId).stream()
				.filter(m -> !m.getUsuarioId().equals(usuarioIdAfectado))
				.anyMatch(m -> m.getRol().puedeRevisar());
		if (!quedaOtro) {
			throw new BalanceMinimoRolException(proyectoId, "gerente, supervisor o socio");
		}
	}

	public List<FaseIndiceResponse> obtenerFasesIndice(Long proyectoId) {
		obtenerProyecto(proyectoId);
		List<Fase> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId);
		return fases.stream()
				.collect(Collectors.groupingBy(Fase::getFasePadre, LinkedHashMap::new, Collectors.toList()))
				.entrySet()
				.stream()
				.map(entry -> {
					short fasePadre = entry.getKey();
					List<Fase> fasesDelPadre = entry.getValue();
					// "Progreso" mide contenido cargado (ya pasó por PREPARADO al menos una vez), no aprobación —
					// un padre puede estar 100% preparado y en revisión sin que ninguna sub-fase esté aprobada todavía.
					long conContenido = fasesDelPadre.stream().filter(f -> f.getEstado() != null).count();
					int progreso = (int) Math.round(100.0 * conContenido / fasesDelPadre.size());
					return new FaseIndiceResponse(
							fasePadre,
							FaseCatalogo.NOMBRES_FASE_PADRE.get(fasePadre),
							progreso,
							fasesDelPadre.stream().map(FaseResumenResponse::desde).toList());
				})
				.toList();
	}

	private Proyecto obtenerProyecto(Long id) {
		return proyectoRepository.findById(id).orElseThrow(() -> new ProyectoNoEncontradoException(id));
	}

	private void validarUsuarioExiste(Long usuarioId) {
		if (!usuarioRepository.existsById(usuarioId)) {
			throw new UsuarioNoEncontradoException(usuarioId);
		}
	}

	private void validarFechas(LocalDate inicio, LocalDate fin) {
		if (fin.isBefore(inicio)) {
			throw new FechasInvalidasException("fechaFin no puede ser anterior a fechaInicio");
		}
		FechasRazonables.validarRango("El encargo", "La fecha de inicio", inicio, "La fecha de fin", fin);
	}
}
