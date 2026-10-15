package bo.edu.ucb.saducb.modules.nota.service;

import bo.edu.ucb.saducb.common.FechasRazonables;
import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.common.exception.FaseNoEncontradaException;
import bo.edu.ucb.saducb.common.exception.NotaNoEncontradaException;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.nota.dto.CambioDeNotaRequest;
import bo.edu.ucb.saducb.modules.nota.dto.NotaEventoResponse;
import bo.edu.ucb.saducb.modules.nota.dto.NotaRequest;
import bo.edu.ucb.saducb.modules.nota.dto.NotaResponse;
import bo.edu.ucb.saducb.modules.nota.entity.NotaEvento;
import bo.edu.ucb.saducb.modules.nota.entity.NotaSubfase;
import bo.edu.ucb.saducb.modules.nota.repository.NotaEventoRepository;
import bo.edu.ucb.saducb.modules.nota.repository.NotaSubfaseRepository;
import bo.edu.ucb.saducb.modules.notificacion.service.NotificacionService;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoMiembroRepository;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoRepository;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Notas y tareas por sub-fase (V49, B5 del Dr. Mendoza; decisiones del autor del 2026-10-06).
 *
 * <ul>
 *   <li>Un miembro escribe una nota para otro miembro del proyecto o para sí mismo, con fecha límite opcional.
 *   <li><b>Solo la ven quien la escribió y quien la recibe</b>: ni el resto del equipo ni el administrador. A cualquier
 *       otro, la nota no existe (404, para no revelarla).
 *   <li>Quien la escribió la edita o la borra; quien la recibe la marca como lista o la reabre.
 *   <li>No son contenido de la sub-fase: se pueden escribir y marcar también con la sub-fase revisada o aprobada, y no la
 *       pasan a «En proceso» (no pasan por {@code FaseService}).
 *   <li>Avisos a la campana: a quien la recibe, cuando se la mandan; a quien la escribió, cuando el otro la marca como
 *       lista. Nunca a uno mismo.
 *   <li><b>Devolver y reasignar</b> (V51, decisión del autor del 2026-10-06): quien la escribió la devuelve cuando el otro
 *       la marcó como lista (vuelve a «Pendiente», motivo obligatorio) o la pasa a otro miembro (motivo opcional). Quien
 *       la recibe no la rechaza: si no le corresponde, se lo dice con una nota. Cada vuelta queda en {@code nota_evento}.
 * </ul>
 */
@Service
public class NotaSubfaseService {

	/** Cuánto del texto de la nota va en el aviso de la campana. */
	static final int LARGO_EN_AVISO = 120;

	private final NotaSubfaseRepository notaRepository;
	private final NotaEventoRepository eventoRepository;
	private final FaseRepository faseRepository;
	private final ProyectoRepository proyectoRepository;
	private final ProyectoMiembroRepository proyectoMiembroRepository;
	private final UsuarioRepository usuarioRepository;
	private final NotificacionService notificacionService;

	@PersistenceContext
	private EntityManager entityManager;

	public NotaSubfaseService(
			NotaSubfaseRepository notaRepository,
			NotaEventoRepository eventoRepository,
			FaseRepository faseRepository,
			ProyectoRepository proyectoRepository,
			ProyectoMiembroRepository proyectoMiembroRepository,
			UsuarioRepository usuarioRepository,
			NotificacionService notificacionService) {
		this.notaRepository = notaRepository;
		this.eventoRepository = eventoRepository;
		this.faseRepository = faseRepository;
		this.proyectoRepository = proyectoRepository;
		this.proyectoMiembroRepository = proyectoMiembroRepository;
		this.usuarioRepository = usuarioRepository;
		this.notificacionService = notificacionService;
	}

	/** Las de la sub-fase que quien pide escribió o recibió, de la más nueva a la más vieja. */
	@Transactional(readOnly = true)
	public List<NotaResponse> listar(Long faseId) {
		obtenerFase(faseId);
		Long yo = usuarioAutenticado().getId();
		List<NotaSubfase> notas = notaRepository.visiblesEnFase(faseId, yo);
		Datos datos = datosDe(notas);
		return notas.stream().map(n -> NotaResponse.desde(n, datos.nombres()::get, yo, datos.historial(n))).toList();
	}

	@Transactional
	public NotaResponse crear(Long faseId, NotaRequest request) {
		Fase fase = obtenerFase(faseId);
		Usuario yo = usuarioAutenticado();
		validarDestinatario(fase, request.destinatarioId());
		FechasRazonables.validarDesdeHoy("La fecha límite", request.fechaLimite(), null);
		NotaSubfase n = new NotaSubfase();
		n.setFaseId(faseId);
		n.setAutorId(yo.getId());
		n.setDestinatarioId(request.destinatarioId());
		n.setTexto(request.texto().strip());
		n.setFechaLimite(request.fechaLimite());
		NotaResponse respuesta = guardar(n, yo.getId());
		if (!n.getDestinatarioId().equals(yo.getId())) {
			avisar(n.getDestinatarioId(), fase, yo.getNombre() + " te dejó una nota en la sub-fase " + fase.getCodigo() + ": «"
					+ recortar(n.getTexto()) + "»");
		}
		return respuesta;
	}

	/** Solo quien la escribió. El destinatario no cambia. */
	@Transactional
	public NotaResponse actualizar(Long notaId, NotaRequest request) {
		Long yo = usuarioAutenticado().getId();
		NotaSubfase n = obtenerVisible(notaId, yo);
		exigir(n.getAutorId().equals(yo), "Solo quien escribió la nota puede editarla.");
		if (request.version() != null && !Objects.equals(request.version(), n.getActualizadoEn())) {
			throw new OptimisticLockingFailureException("La versión enviada para la nota " + notaId + " no coincide.");
		}
		// De hoy en adelante, salvo la que ya tenía: una nota vencida se sigue pudiendo editar sin cambiarle la fecha.
		FechasRazonables.validarDesdeHoy("La fecha límite", request.fechaLimite(), n.getFechaLimite());
		n.setTexto(request.texto().strip());
		if (!Objects.equals(n.getFechaLimite(), request.fechaLimite())) {
			// Con otra fecha, los recordatorios de la anterior ya no valen (V50).
			n.setFechaLimite(request.fechaLimite());
			n.setRecordadaAntesEn(null);
			n.setRecordadaDiaEn(null);
		}
		return guardar(n, yo);
	}

	/** Solo quien la escribió. */
	@Transactional
	public void eliminar(Long notaId) {
		Long yo = usuarioAutenticado().getId();
		NotaSubfase n = obtenerVisible(notaId, yo);
		exigir(n.getAutorId().equals(yo), "Solo quien escribió la nota puede borrarla.");
		notaRepository.delete(n);
	}

	/**
	 * Quien la recibe la marca como lista ({@code lista = true}) o la reabre ({@code false}). Al marcarla, si la escribió
	 * otro, le llega el aviso. Marcar una que ya estaba lista no cambia la fecha ni vuelve a avisar.
	 */
	@Transactional
	public NotaResponse marcarLista(Long notaId, boolean lista) {
		Usuario yo = usuarioAutenticado();
		NotaSubfase n = obtenerVisible(notaId, yo.getId());
		exigir(n.getDestinatarioId().equals(yo.getId()), "Solo quien recibió la nota puede marcarla como lista.");
		boolean estabaLista = n.getListaEn() != null;
		if (lista == estabaLista) {
			return responder(n, yo.getId());
		}
		n.setListaEn(lista ? OffsetDateTime.now() : null);
		NotaResponse respuesta = guardar(n, yo.getId());
		if (lista && !n.getAutorId().equals(yo.getId())) {
			Fase fase = obtenerFase(n.getFaseId());
			avisar(n.getAutorId(), fase, yo.getNombre() + " marcó como lista tu nota en la sub-fase " + fase.getCodigo()
					+ ": «" + recortar(n.getTexto()) + "»");
		}
		return respuesta;
	}

	/**
	 * Quien la escribió la **devuelve**: estaba lista y vuelve a «Pendiente», con un motivo obligatorio que ve quien la
	 * tiene. Con {@code destinatarioId} distinto, además se la pasa a otra persona. No es para una nota personal: esa la
	 * reabre uno mismo.
	 */
	@Transactional
	public NotaResponse devolver(Long notaId, CambioDeNotaRequest request) {
		Usuario yo = usuarioAutenticado();
		NotaSubfase n = obtenerParaCambiar(notaId, yo, request, "devolverla");
		if (n.getListaEn() == null) {
			throw new CampoInvalidoException("nota", "solo se devuelve un pendiente que se marcó como listo");
		}
		if (n.getDestinatarioId().equals(yo.getId())) {
			throw new CampoInvalidoException("nota", "una nota personal no se devuelve: se reabre");
		}
		if (request.motivo() == null || request.motivo().isBlank()) {
			throw new CampoInvalidoException("motivo", "escribe por qué la devuelves");
		}
		Long nuevo = request.destinatarioId() == null ? n.getDestinatarioId() : request.destinatarioId();
		return cambiar(n, yo, NotaEvento.Tipo.DEVUELTA, nuevo, request.motivo().strip());
	}

	/** Quien la escribió la **reasigna** a otro miembro (o a sí mismo), con un motivo opcional. Vuelve a «Pendiente». */
	@Transactional
	public NotaResponse reasignar(Long notaId, CambioDeNotaRequest request) {
		Usuario yo = usuarioAutenticado();
		NotaSubfase n = obtenerParaCambiar(notaId, yo, request, "reasignarla");
		if (request.destinatarioId() == null) {
			throw new CampoInvalidoException("destinatarioId", "elige a quién se la pasas");
		}
		if (request.destinatarioId().equals(n.getDestinatarioId())) {
			throw new CampoInvalidoException("destinatarioId", "ya es de esa persona");
		}
		String motivo = request.motivo() == null || request.motivo().isBlank() ? null : request.motivo().strip();
		return cambiar(n, yo, NotaEvento.Tipo.REASIGNADA, request.destinatarioId(), motivo);
	}

	private NotaSubfase obtenerParaCambiar(Long notaId, Usuario yo, CambioDeNotaRequest request, String accion) {
		NotaSubfase n = obtenerVisible(notaId, yo.getId());
		exigir(n.getAutorId().equals(yo.getId()), "Solo quien escribió el pendiente puede " + accion + ".");
		if (request.version() != null && !Objects.equals(request.version(), n.getActualizadoEn())) {
			throw new OptimisticLockingFailureException("La versión enviada para la nota " + notaId + " no coincide.");
		}
		return n;
	}

	/**
	 * Devuelve o reasigna: vuelve a «Pendiente», los recordatorios empiezan de nuevo (para quien la tiene ahora), queda la
	 * vuelta en el historial y se avisa. A la persona nueva se le dice qué le llegó; a la anterior, que ya no es suya
	 * (deja de verla: la nota es privada entre quien la escribió y quien la tiene).
	 */
	private NotaResponse cambiar(NotaSubfase n, Usuario yo, NotaEvento.Tipo tipo, Long nuevo, String motivo) {
		Fase fase = obtenerFase(n.getFaseId());
		Long anterior = n.getDestinatarioId();
		if (!nuevo.equals(anterior)) {
			validarDestinatario(fase, nuevo);
		}
		n.setDestinatarioId(nuevo);
		n.setListaEn(null);
		n.setRecordadaAntesEn(null);
		n.setRecordadaDiaEn(null);
		notaRepository.saveAndFlush(n);
		eventoRepository.save(new NotaEvento(n.getId(), tipo, motivo, anterior, nuevo, yo.getId()));
		entityManager.refresh(n);

		String tarea = "«" + recortar(n.getTexto()) + "»";
		String conMotivo = motivo == null ? "" : ". Motivo: " + recortar(motivo);
		Map<Long, String> nombres = nombres(Stream.of(anterior, nuevo));
		if (nuevo.equals(anterior)) {
			avisar(nuevo, fase, yo.getNombre() + " devolvió tu pendiente " + tarea + " (sub-fase " + fase.getCodigo() + ")" + conMotivo);
		} else {
			if (!nuevo.equals(yo.getId())) {
				avisar(nuevo, fase, yo.getNombre() + " te " + (tipo == NotaEvento.Tipo.DEVUELTA ? "devolvió y pasó" : "reasignó")
						+ " un pendiente en la sub-fase " + fase.getCodigo() + ": " + tarea + conMotivo);
			}
			if (!anterior.equals(yo.getId())) {
				avisar(anterior, fase, yo.getNombre() + " reasignó a " + nombres.get(nuevo) + " el pendiente " + tarea
						+ " de la sub-fase " + fase.getCodigo() + ".");
			}
		}
		return responder(n, yo.getId());
	}

	/**
	 * «Mis tareas»: las abiertas que recibió quien pide, en todos sus proyectos (solo los que sigue integrando), primero
	 * las que tienen fecha límite —la más cercana arriba— y después las demás, de la más vieja a la más nueva.
	 */
	@Transactional(readOnly = true)
	public List<NotaResponse> misTareas() {
		Long yo = usuarioAutenticado().getId();
		List<NotaSubfase> notas = notaRepository.findByDestinatarioIdAndListaEnIsNull(yo);
		Map<Long, Fase> fases = faseRepository.findAllById(notas.stream().map(NotaSubfase::getFaseId).distinct().toList())
				.stream()
				.collect(Collectors.toMap(Fase::getId, Function.identity()));
		Map<Long, Proyecto> proyectos = proyectoRepository
				.findAllById(fases.values().stream().map(Fase::getProyectoId).distinct().toList())
				.stream()
				.filter(p -> proyectoMiembroRepository.existsByProyectoIdAndUsuarioId(p.getId(), yo))
				.collect(Collectors.toMap(Proyecto::getId, Function.identity()));
		Datos datos = datosDe(notas);
		return notas.stream()
				.filter(n -> fases.containsKey(n.getFaseId()) && proyectos.containsKey(fases.get(n.getFaseId()).getProyectoId()))
				.sorted(Comparator.comparing(NotaSubfase::getFechaLimite, Comparator.nullsLast(Comparator.<LocalDate>naturalOrder()))
						.thenComparing(NotaSubfase::getCreadaEn)
						.thenComparing(NotaSubfase::getId))
				.map(n -> {
					Fase f = fases.get(n.getFaseId());
					Proyecto p = proyectos.get(f.getProyectoId());
					return NotaResponse.desde(
							n, datos.nombres()::get, yo, datos.historial(n), p.getId(), p.getNombre(), f.getCodigo(), f.getNombre());
				})
				.toList();
	}

	/** Guarda y relee: la versión devuelta tiene que ser la que el próximo PUT compare (como en los riesgos). */
	private NotaResponse guardar(NotaSubfase n, Long yo) {
		notaRepository.saveAndFlush(n);
		entityManager.refresh(n);
		return responder(n, yo);
	}

	private NotaResponse responder(NotaSubfase n, Long yo) {
		Datos datos = datosDe(List.of(n));
		return NotaResponse.desde(n, datos.nombres()::get, yo, datos.historial(n));
	}

	/** Los nombres y el historial de varias notas, con una consulta para cada cosa (no una por nota). */
	private record Datos(Map<Long, String> nombres, Map<Long, List<NotaEventoResponse>> historiales) {

		List<NotaEventoResponse> historial(NotaSubfase n) {
			return historiales.getOrDefault(n.getId(), List.of());
		}
	}

	private Datos datosDe(Collection<NotaSubfase> notas) {
		List<Long> ids = notas.stream().map(NotaSubfase::getId).toList();
		List<NotaEvento> eventos = ids.isEmpty() ? List.of() : eventoRepository.findByNotaIdInOrderByCreadoEnAscIdAsc(ids);
		Map<Long, String> nombres = nombres(Stream.concat(
				notas.stream().flatMap(n -> Stream.of(n.getAutorId(), n.getDestinatarioId())),
				eventos.stream().flatMap(e -> Stream.of(e.getDeId(), e.getAId(), e.getActorId()))));
		Map<Long, List<NotaEventoResponse>> historiales = eventos.stream()
				.collect(Collectors.groupingBy(
						NotaEvento::getNotaId,
						Collectors.mapping(e -> NotaEventoResponse.desde(e, nombres::get), Collectors.toList())));
		return new Datos(nombres, historiales);
	}

	/** Un miembro del proyecto (o uno mismo): si no, 400 nombrando el campo. */
	private void validarDestinatario(Fase fase, Long destinatarioId) {
		if (destinatarioId == null) {
			throw new CampoInvalidoException("destinatarioId", "elige para quién es la nota");
		}
		if (!proyectoMiembroRepository.existsByProyectoIdAndUsuarioId(fase.getProyectoId(), destinatarioId)) {
			throw new CampoInvalidoException("destinatarioId", "no es un miembro de este proyecto");
		}
	}

	private void avisar(Long usuarioId, Fase fase, String mensaje) {
		notificacionService.notificar(usuarioId, fase.getProyectoId(), fase.getId(), mensaje);
	}

	/** El texto de la nota en una línea y recortado, para los avisos (también los recordatorios). */
	static String recortar(String texto) {
		String limpio = texto.replaceAll("\\s+", " ").strip();
		return limpio.length() <= LARGO_EN_AVISO ? limpio : limpio.substring(0, LARGO_EN_AVISO - 1).strip() + "…";
	}

	/**
	 * La nota, si quien pide la escribió o la recibió **y sigue en el proyecto**; si no, para él no existe (404). Así
	 * coincide con «Mis tareas», que tampoco muestra las de un proyecto que se dejó: con el id que ya tenía, alguien que
	 * salió no puede seguir editando, borrando ni marcando notas de ahí.
	 */
	private NotaSubfase obtenerVisible(Long notaId, Long yo) {
		return notaRepository.findById(notaId)
				.filter(n -> n.getAutorId().equals(yo) || n.getDestinatarioId().equals(yo))
				.filter(n -> faseRepository.findById(n.getFaseId())
						.map(f -> proyectoMiembroRepository.existsByProyectoIdAndUsuarioId(f.getProyectoId(), yo))
						.orElse(false))
				.orElseThrow(() -> new NotaNoEncontradaException(notaId));
	}

	private static void exigir(boolean condicion, String motivo) {
		if (!condicion) {
			throw new AccessDeniedException(motivo);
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

	private static Usuario usuarioAutenticado() {
		Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
		if (autenticacion != null && autenticacion.getPrincipal() instanceof CustomUserDetails usuario) {
			return usuario.getUsuario();
		}
		throw new AccessDeniedException("Sin sesión");
	}
}
