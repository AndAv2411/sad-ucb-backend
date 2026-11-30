package bo.edu.ucb.saducb.modules.cuestionario.service;

import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.common.exception.FaseNoEncontradaException;
import bo.edu.ucb.saducb.common.exception.PreguntaNoEncontradaException;
import bo.edu.ucb.saducb.modules.actividad.entity.TipoActividad;
import bo.edu.ucb.saducb.modules.actividad.service.ActividadProyectoService;
import bo.edu.ucb.saducb.modules.ciclo.repository.CicloAuditoriaRepository;
import bo.edu.ucb.saducb.modules.cuestionario.dto.DesdeBancoRequest;
import bo.edu.ucb.saducb.modules.cuestionario.dto.DesdeBancoResponse;
import bo.edu.ucb.saducb.modules.cuestionario.dto.PreguntaCuestionarioRequest;
import bo.edu.ucb.saducb.modules.cuestionario.dto.PreguntaCuestionarioResponse;
import bo.edu.ucb.saducb.modules.cuestionario.dto.RevisarPreguntaRequest;
import bo.edu.ucb.saducb.modules.cuestionario.entity.BancoPregunta;
import bo.edu.ucb.saducb.modules.cuestionario.entity.EstadoPregunta;
import bo.edu.ucb.saducb.modules.cuestionario.entity.PreguntaCuestionario;
import bo.edu.ucb.saducb.modules.cuestionario.repository.CuestionarioRespuestaRepository;
import bo.edu.ucb.saducb.modules.cuestionario.repository.CuestionarioSeccionRepository;
import bo.edu.ucb.saducb.modules.cuestionario.repository.PreguntaCuestionarioRepository;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.modules.notificacion.service.NotificacionService;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import bo.edu.ucb.saducb.shared.ia.JustificacionAceptacion;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Las preguntas del cuestionario de control interno de la 3.1, por ciclo (V48, B4 del Dr. Mendoza; decisiones del
 * autor del 2026-10-01).
 *
 * <ul>
 *   <li>Escribirlas, editarlas y borrarlas: cualquier miembro. Es contenido de la sub-fase ({@code registrarEdicion}).
 *   <li>Aprobarlas o rechazarlas, con motivo: gerente, supervisor o socio. No es contenido: solo exige que la sub-fase
 *       se pueda editar ({@code validarNoAprobada}). Quien revisó puede cambiar de opinión directamente (aprobar una
 *       rechazada o rechazar una aprobada).
 *   <li><b>Editar el texto de una pregunta ya revisada la devuelve a PENDIENTE</b>: la revisión era sobre otro texto. Una
 *       rechazada se corrige así. Guardar el mismo texto no cambia nada.
 * </ul>
 *
 * Aprobar y rechazar también comparan la {@code version}: sin eso se podría aprobar un texto que otro cambió un segundo
 * antes sin haberlo visto. Las firmas de la sub-fase según las preguntas están en {@link FirmasDelCuestionario}.
 */
@Service
public class PreguntaCuestionarioService {

	private final PreguntaCuestionarioRepository preguntaRepository;
	private final CuestionarioSeccionRepository seccionRepository;
	private final CuestionarioRespuestaRepository respuestaRepository;
	private final FaseRepository faseRepository;
	private final FaseService faseService;
	private final CicloAuditoriaRepository cicloAuditoriaRepository;
	private final UsuarioRepository usuarioRepository;
	private final NotificacionService notificacionService;
	private final BancoPreguntaService bancoPreguntaService;
	private final ActividadProyectoService actividadService;

	@PersistenceContext
	private EntityManager entityManager;

	public PreguntaCuestionarioService(
			PreguntaCuestionarioRepository preguntaRepository,
			CuestionarioSeccionRepository seccionRepository,
			CuestionarioRespuestaRepository respuestaRepository,
			FaseRepository faseRepository,
			FaseService faseService,
			CicloAuditoriaRepository cicloAuditoriaRepository,
			UsuarioRepository usuarioRepository,
			NotificacionService notificacionService,
			BancoPreguntaService bancoPreguntaService,
			ActividadProyectoService actividadService) {
		this.preguntaRepository = preguntaRepository;
		this.seccionRepository = seccionRepository;
		this.respuestaRepository = respuestaRepository;
		this.faseRepository = faseRepository;
		this.faseService = faseService;
		this.cicloAuditoriaRepository = cicloAuditoriaRepository;
		this.usuarioRepository = usuarioRepository;
		this.notificacionService = notificacionService;
		this.bancoPreguntaService = bancoPreguntaService;
		this.actividadService = actividadService;
	}

	@Transactional(readOnly = true)
	public List<PreguntaCuestionarioResponse> listar(Long faseId) {
		obtenerFase(faseId);
		List<PreguntaCuestionario> preguntas = preguntaRepository.enOrden(faseId);
		Map<Long, String> nombres = nombres(preguntas.stream()
				.flatMap(p -> Stream.of(p.getCreadoPor(), p.getRevisadoPor())));
		return preguntas.stream().map(p -> PreguntaCuestionarioResponse.desde(p, nombres::get)).toList();
	}

	@Transactional
	public PreguntaCuestionarioResponse crear(Long faseId, PreguntaCuestionarioRequest request) {
		Fase fase = faseDelCuestionario(faseId, request.cicloId());
		validarSeccion(faseId, request.cicloId(), request.seccionId());
		faseService.registrarEdicion(faseId);
		PreguntaCuestionario p = new PreguntaCuestionario();
		p.setFaseId(faseId);
		p.setCicloId(request.cicloId());
		p.setSeccionId(request.seccionId());
		// Al final del ciclo (V61): dentro de su sección queda última, que es lo que se espera al agregar.
		p.setOrden(preguntaRepository.maximoOrden(faseId, request.cicloId()) + 1);
		p.setTexto(request.texto().strip());
		p.setCreadoPor(usuarioAutenticado().getId());
		// La procedencia de la IA, solo al crear (V74), como en los asuntos clave: editar no la cambia.
		p.setSugeridoPorIa(Boolean.TRUE.equals(request.sugeridoPorIa()));
		p.setSinRespaldoNormativo(p.isSugeridoPorIa() && Boolean.TRUE.equals(request.sinRespaldoNormativo()));
		p.setJustificacionAceptacion(
				JustificacionAceptacion.alCrear(p.isSugeridoPorIa(), request.justificacionAceptacion()));
		p.setFuente(p.isSugeridoPorIa() ? fuenteLimpia(request.fuente()) : null);
		PreguntaCuestionarioResponse respuesta = guardar(p);
		// Una entrada por pregunta, como en los asuntos clave y los riesgos: la de la IA ya dice qué se agregó, y
		// «escribió una pregunta» sería falso.
		if (p.isSugeridoPorIa()) {
			actividadService.registrar(fase, TipoActividad.SUGERENCIA_IA_ACEPTADA, "que", "PREGUNTA_CONTROL",
					"texto", p.getTexto(), "ciclo", p.getCicloNombre(), "justificacion", p.getJustificacionAceptacion(),
					"sinRespaldo", p.isSinRespaldoNormativo() ? true : null);
		} else {
			actividadService.registrar(fase, TipoActividad.PREGUNTA_ESCRITA, "texto", p.getTexto(), "ciclo", p.getCicloNombre());
		}
		return respuesta;
	}

	/**
	 * Copia preguntas del banco (V57) a la 3.1, como si se hubieran escrito a mano: pendientes, a nombre de quien las
	 * agrega y con las mismas reglas que {@link #crear}, en el ciclo elegido o sin ciclo (V58). Las que ese destino ya
	 * tiene (mismo texto, sin mirar mayúsculas, tildes ni puntuación de los bordes) se saltan y se cuentan. Todo o nada:
	 * una pregunta que ya no está en el banco es un 400 y no se agrega ninguna.
	 */
	@Transactional
	public DesdeBancoResponse agregarDesdeBanco(Long faseId, DesdeBancoRequest request) {
		Fase fase = faseDelCuestionario(faseId, request.cicloId());
		List<BancoPregunta> delBanco = bancoPreguntaService.obtenerVarias(request.preguntaIds());
		validarSeccion(faseId, request.cicloId(), request.seccionId());
		faseService.registrarEdicion(faseId);
		int orden = preguntaRepository.maximoOrden(faseId, request.cicloId());
		Set<String> vistas = preguntaRepository.findByFaseIdOrderByCreadoEnAscIdAsc(faseId).stream()
				.filter(p -> Objects.equals(p.getCicloId(), request.cicloId()))
				.map(p -> BancoPreguntaService.comparable(p.getTexto()))
				.collect(Collectors.toCollection(HashSet::new));
		Long autor = usuarioAutenticado().getId();
		List<PreguntaCuestionarioResponse> creadas = new ArrayList<>();
		for (BancoPregunta b : delBanco) {
			if (!vistas.add(BancoPreguntaService.comparable(b.getTexto()))) {
				continue;
			}
			PreguntaCuestionario p = new PreguntaCuestionario();
			p.setFaseId(faseId);
			p.setCicloId(request.cicloId());
			p.setSeccionId(request.seccionId());
			p.setOrden(++orden);
			p.setTexto(b.getTexto());
			p.setBancoPreguntaId(b.getId());
			p.setCreadoPor(autor);
			creadas.add(guardar(p));
		}
		int omitidas = delBanco.size() - creadas.size();
		// Una entrada por vez, no una por pregunta; si todas ya estaban, no se agregó nada.
		if (!creadas.isEmpty()) {
			actividadService.registrar(fase, TipoActividad.PREGUNTAS_DESDE_BANCO,
					"cantidad", creadas.size(), "omitidas", omitidas, "ciclo", creadas.getFirst().cicloNombre());
		}
		return new DesdeBancoResponse(creadas, omitidas);
	}

	@Transactional
	public PreguntaCuestionarioResponse actualizar(Long preguntaId, PreguntaCuestionarioRequest request) {
		PreguntaCuestionario p = obtenerPregunta(preguntaId);
		faseService.registrarEdicion(p.getFaseId());
		compararVersion(p, request.version());
		p.setJustificacionAceptacion(JustificacionAceptacion.alEditar(
				p.isSugeridoPorIa(), p.getJustificacionAceptacion(), request.justificacionAceptacion()));
		String texto = request.texto().strip();
		if (!texto.equals(p.getTexto())) {
			boolean estabaRevisada = p.getEstado() != EstadoPregunta.PENDIENTE;
			p.setTexto(texto);
			p.volverAPendiente();
			// La respuesta del llenado (V62) era a otro texto: se borra. Rechazar y volver a aprobar sin cambiar el texto
			// la conserva, porque no pasa por acá.
			respuestaRepository.findById(p.getId()).ifPresent(respuestaRepository::delete);
			actividadService.registrarEnFase(p.getFaseId(), TipoActividad.PREGUNTA_EDITADA,
					"texto", texto, "ciclo", p.getCicloNombre(), "volvioAPendiente", estabaRevisada);
		}
		return guardar(p);
	}

	@Transactional
	public void eliminar(Long preguntaId) {
		PreguntaCuestionario p = obtenerPregunta(preguntaId);
		faseService.registrarEdicion(p.getFaseId());
		actividadService.registrarEnFase(p.getFaseId(), TipoActividad.PREGUNTA_BORRADA,
				"texto", p.getTexto(), "ciclo", p.getCicloNombre());
		preguntaRepository.delete(p);
	}

	@Transactional
	public PreguntaCuestionarioResponse aprobar(Long preguntaId, RevisarPreguntaRequest request) {
		PreguntaCuestionario p = obtenerPregunta(preguntaId);
		faseService.validarNoAprobada(p.getFaseId());
		compararVersion(p, request.version());
		p.setEstado(EstadoPregunta.APROBADA);
		p.setMotivoRechazo(null);
		p.setRevisadoPor(usuarioAutenticado().getId());
		p.setRevisadoEn(OffsetDateTime.now());
		PreguntaCuestionarioResponse respuesta = guardar(p);
		actividadService.registrarEnFase(p.getFaseId(), TipoActividad.PREGUNTA_APROBADA,
				"texto", p.getTexto(), "ciclo", p.getCicloNombre());
		return respuesta;
	}

	@Transactional
	public PreguntaCuestionarioResponse rechazar(Long preguntaId, RevisarPreguntaRequest request) {
		if (request.motivo() == null || request.motivo().isBlank()) {
			throw new CampoInvalidoException("motivo", "escribe por qué se rechaza la pregunta");
		}
		PreguntaCuestionario p = obtenerPregunta(preguntaId);
		faseService.validarNoAprobada(p.getFaseId());
		compararVersion(p, request.version());
		Usuario revisor = usuarioAutenticado();
		p.setEstado(EstadoPregunta.RECHAZADA);
		p.setMotivoRechazo(request.motivo().strip());
		p.setRevisadoPor(revisor.getId());
		p.setRevisadoEn(OffsetDateTime.now());
		PreguntaCuestionarioResponse respuesta = guardar(p);
		actividadService.registrarEnFase(p.getFaseId(), TipoActividad.PREGUNTA_RECHAZADA,
				"texto", p.getTexto(), "ciclo", p.getCicloNombre(), "motivo", p.getMotivoRechazo());
		// A quien la escribió, para que la corrija; si la rechazó quien la escribió, ya lo sabe.
		if (!p.getCreadoPor().equals(revisor.getId())) {
			Fase fase = obtenerFase(p.getFaseId());
			notificacionService.notificar(
					p.getCreadoPor(),
					fase.getProyectoId(),
					fase.getId(),
					revisor.getNombre() + " rechazó una pregunta del cuestionario "
							+ (p.getCicloNombre() == null ? "sin ciclo" : "de " + p.getCicloNombre())
							+ " (3.1): " + p.getMotivoRechazo());
		}
		return respuesta;
	}

	/**
	 * Guarda y relee: Postgres redondea {@code actualizado_en} a microsegundos, y la versión devuelta tiene que ser la
	 * que el próximo PUT va a comparar (como en {@code RiesgoService}). Releer también trae el nombre del ciclo.
	 */
	private PreguntaCuestionarioResponse guardar(PreguntaCuestionario p) {
		preguntaRepository.saveAndFlush(p);
		entityManager.refresh(p);
		Map<Long, String> nombres = nombres(Stream.of(p.getCreadoPor(), p.getRevisadoPor()));
		return PreguntaCuestionarioResponse.desde(p, nombres::get);
	}

	/** La fuente que trajo la sugerencia, sin espacios de más; vacía queda null. */
	private static String fuenteLimpia(String fuente) {
		return fuente == null || fuente.isBlank() ? null : fuente.strip();
	}

	private static void compararVersion(PreguntaCuestionario p, OffsetDateTime version) {
		if (version != null && !Objects.equals(version, p.getActualizadoEn())) {
			throw new OptimisticLockingFailureException(
					"La versión enviada para la pregunta " + p.getId() + " no coincide con la actual.");
		}
	}

	/** La sub-fase, si es la 3.1 y el ciclo, si viene, es del proyecto. Sin ciclo, la pregunta va aparte (V58). */
	public Fase faseDelCuestionario(Long faseId, Long cicloId) {
		Fase fase = obtenerFase(faseId);
		if (!FirmasDelCuestionario.CODIGO_FASE.equals(fase.getCodigo())) {
			throw new CampoInvalidoException("faseId", "las preguntas del cuestionario son de la sub-fase 3.1");
		}
		if (cicloId != null) {
			validarCiclo(fase, cicloId);
		}
		return fase;
	}

	/** La sección, si viene, tiene que ser de la misma sub-fase y del mismo ciclo (o las dos sin ciclo). */
	void validarSeccion(Long faseId, Long cicloId, Long seccionId) {
		if (seccionId == null) {
			return;
		}
		boolean propia = seccionRepository.findById(seccionId)
				.map(s -> s.getFaseId().equals(faseId) && Objects.equals(s.getCicloId(), cicloId))
				.orElse(false);
		if (!propia) {
			throw new CampoInvalidoException("seccionId", "no es una sección de este ciclo");
		}
	}

	/** El ciclo tiene que ser del proyecto de la sub-fase. */
	private void validarCiclo(Fase fase, Long cicloId) {
		boolean delProyecto = cicloAuditoriaRepository.findById(cicloId)
				.map(c -> c.getProyectoId().equals(fase.getProyectoId()))
				.orElse(false);
		if (!delProyecto) {
			throw new CampoInvalidoException("cicloId", "no es un ciclo de este proyecto");
		}
	}

	private Map<Long, String> nombres(Stream<Long> ids) {
		List<Long> distintos = ids.filter(Objects::nonNull).distinct().toList();
		if (distintos.isEmpty()) {
			return Map.of();
		}
		return usuarioRepository.findAllById(distintos).stream()
				.collect(Collectors.toMap(Usuario::getId, Usuario::getNombre));
	}

	private Fase obtenerFase(Long faseId) {
		return faseRepository.findById(faseId).orElseThrow(() -> new FaseNoEncontradaException(faseId));
	}

	private PreguntaCuestionario obtenerPregunta(Long id) {
		return preguntaRepository.findById(id).orElseThrow(() -> new PreguntaNoEncontradaException(id));
	}

	/** Las peticiones de escritura siempre llegan autenticadas; sin sesión no se llega hasta acá. */
	private static Usuario usuarioAutenticado() {
		Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
		if (autenticacion != null && autenticacion.getPrincipal() instanceof CustomUserDetails usuario) {
			return usuario.getUsuario();
		}
		throw new AccessDeniedException("Sin sesión");
	}
}
