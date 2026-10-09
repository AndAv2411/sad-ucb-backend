package bo.edu.ucb.saducb.modules.fase.service;

import bo.edu.ucb.saducb.common.audit.Auditable;
import bo.edu.ucb.saducb.common.exception.FaseNoEncontradaException;
import bo.edu.ucb.saducb.common.exception.TransicionInvalidaException;
import bo.edu.ucb.saducb.modules.actividad.entity.TipoActividad;
import bo.edu.ucb.saducb.modules.actividad.service.ActividadProyectoService;
import bo.edu.ucb.saducb.modules.fase.dto.FaseHistorialResponse;
import bo.edu.ucb.saducb.modules.fase.dto.FaseResponse;
import bo.edu.ucb.saducb.modules.fase.dto.FaseResumenResponse;
import bo.edu.ucb.saducb.modules.fase.dto.RecordatorioResponse;
import bo.edu.ucb.saducb.modules.fase.entity.EstadoFase;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.entity.FaseHistorial;
import bo.edu.ucb.saducb.modules.fase.repository.FaseHistorialRepository;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.notificacion.service.NotificacionService;
import bo.edu.ucb.saducb.modules.proyecto.entity.EstadoProyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.ProyectoMiembro;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoMiembroRepository;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoRepository;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * La máquina de estados de las sub-fases, con tres firmas (V37, pedido de auditoría del 2026-09-30):
 *
 * <pre>
 *   Por iniciar / Observado ──preparar──▶ Preparado ──revisar──▶ Revisado ──aprobar──▶ Aprobado (terminal)
 *                              ◀─retirar──            ◀─deshacer revisión─
 *   Preparado / Revisado ──observar──▶ Observado
 * </pre>
 *
 * <ul>
 *   <li><b>Preparar</b> (elaborar) y <b>retirar</b>: cualquier miembro del equipo. Hasta V37 solo SENIOR y JUNIOR;
 *       auditoría pidió que todos puedan llenar la sub-fase, y quien la llena es quien la da por elaborada.
 *   <li><b>Revisar</b> y <b>deshacer la revisión</b>: GERENTE o SUPERVISOR.
 *   <li><b>Aprobar</b>: SOCIO. Terminal, como siempre.
 *   <li><b>Observar</b>: revisores y socio, con comentario obligatorio.
 * </ul>
 *
 * Quien elaboró puede revisar (decisión del usuario): lo que lo hace visible es que cada firma queda con su nombre y
 * su fecha en la sub-fase y en el historial.
 *
 * <p>Desde V48, preparar, revisar y aprobar también preguntan al contenido ({@link CondicionDeFirma}): en la 3.1, las
 * preguntas del cuestionario sin resolver bloquean la firma con un 409 «Firma bloqueada» que dice qué falta.
 */
@Service
public class FaseService {

	private final FaseRepository faseRepository;
	private final FaseHistorialRepository faseHistorialRepository;
	private final ProyectoRepository proyectoRepository;
	private final ProyectoMiembroRepository proyectoMiembroRepository;
	private final NotificacionService notificacionService;
	private final UsuarioRepository usuarioRepository;
	private final List<CondicionDeFirma> condicionesDeFirma;
	private final ActividadProyectoService actividadService;

	public FaseService(
			FaseRepository faseRepository,
			FaseHistorialRepository faseHistorialRepository,
			ProyectoRepository proyectoRepository,
			ProyectoMiembroRepository proyectoMiembroRepository,
			NotificacionService notificacionService,
			UsuarioRepository usuarioRepository,
			List<CondicionDeFirma> condicionesDeFirma,
			ActividadProyectoService actividadService) {
		this.faseRepository = faseRepository;
		this.faseHistorialRepository = faseHistorialRepository;
		this.proyectoRepository = proyectoRepository;
		this.proyectoMiembroRepository = proyectoMiembroRepository;
		this.notificacionService = notificacionService;
		this.usuarioRepository = usuarioRepository;
		this.condicionesDeFirma = condicionesDeFirma;
		this.actividadService = actividadService;
	}

	public FaseResponse obtener(Long id) {
		return responder(obtenerFase(id));
	}

	/**
	 * Las sub-fases anteriores a esta que siguen en "Por iniciar", en orden. Lista vacía si no hay ninguna.
	 *
	 * <p>No juzga nada: quien la llama decide qué hacer con eso. Hoy la usa el MPA (5.2) para advertir antes de
	 * subir la versión final, pero sirve igual para cualquier sub-fase que quiera mirar hacia atrás.
	 */
	public List<FaseResumenResponse> previasPorIniciar(Long faseId) {
		Fase fase = obtenerFase(faseId);
		return faseRepository
				.findByProyectoIdAndOrdenLessThanAndEstadoIsNullOrderByOrden(fase.getProyectoId(), fase.getOrden())
				.stream()
				.map(FaseResumenResponse::desde)
				.toList();
	}

	public List<FaseHistorialResponse> historial(Long id) {
		List<FaseHistorial> filas = faseHistorialRepository.findByFaseIdOrderByCreadoEnDesc(id);
		Map<Long, String> nombres = nombres(filas.stream().map(FaseHistorial::getUsuarioId));
		return filas.stream().map(h -> FaseHistorialResponse.desde(h, nombres.get(h.getUsuarioId()))).toList();
	}

	@Transactional
	@Auditable(accion = "FASE_PREPARADA")
	public FaseResponse preparar(Long faseId, Long usuarioId) {
		Fase fase = obtenerFase(faseId);
		EstadoFase anterior = fase.getEstado();
		if (anterior != null && anterior != EstadoFase.EN_PROCESO && anterior != EstadoFase.OBSERVADO) {
			throw new TransicionInvalidaException(anterior, "preparar");
		}
		verificarCondiciones(fase, CondicionDeFirma.Firma.PREPARAR);
		fase.setEstado(EstadoFase.PREPARADO);
		fase.setPreparadoPor(usuarioId);
		fase.setPreparadoEn(OffsetDateTime.now());
		// Una vuelta nueva: la revisión de la vuelta anterior, si la hubo, ya no vale para esta.
		fase.setRevisadoPor(null);
		fase.setRevisadoEn(null);
		faseHistorialRepository.save(new FaseHistorial(faseId, anterior, EstadoFase.PREPARADO, null, usuarioId));
		actividadService.registrar(fase, TipoActividad.FASE_PREPARADA);
		notificar(fase, usuarioId, quienesRevisan(fase.getProyectoId()), "fue preparada y espera tu revisión.");
		recalcularEstadoProyecto(fase.getProyectoId());
		return responder(fase);
	}

	/**
	 * Un gerente, un supervisor o el socio da por revisado lo elaborado; queda esperando la aprobación del socio. Si
	 * revisó el socio, el aviso les llega a los demás socios: quien revisó ya sabe lo que hizo.
	 */
	@Transactional
	@Auditable(accion = "FASE_REVISADA")
	public FaseResponse revisar(Long faseId, Long usuarioId) {
		Fase fase = obtenerFase(faseId);
		EstadoFase anterior = fase.getEstado();
		if (anterior != EstadoFase.PREPARADO) {
			throw new TransicionInvalidaException(anterior, "revisar");
		}
		verificarCondiciones(fase, CondicionDeFirma.Firma.REVISAR);
		fase.setEstado(EstadoFase.REVISADO);
		fase.setRevisadoPor(usuarioId);
		fase.setRevisadoEn(OffsetDateTime.now());
		faseHistorialRepository.save(new FaseHistorial(faseId, anterior, EstadoFase.REVISADO, null, usuarioId));
		actividadService.registrar(fase, TipoActividad.FASE_REVISADA);
		notificar(fase, usuarioId, m -> m.getRol().esSocio(), "fue revisada y espera tu aprobación.");
		recalcularEstadoProyecto(fase.getProyectoId());
		return responder(fase);
	}

	/**
	 * Deshacer la revisión: el revisor que la dio por revisada por error la devuelve a Preparado. Es el equivalente de
	 * "retirar de revisión" un paso más arriba, y por el mismo motivo: observar exige un comentario y deja en el
	 * historial una objeción que no fue tal. Solo desde REVISADO: lo aprobado no se deshace.
	 */
	@Transactional
	@Auditable(accion = "REVISION_DESHECHA")
	public FaseResponse deshacerRevision(Long faseId, Long usuarioId) {
		Fase fase = obtenerFase(faseId);
		EstadoFase anterior = fase.getEstado();
		if (anterior != EstadoFase.REVISADO) {
			throw new TransicionInvalidaException(anterior, "deshacer la revisión de");
		}
		fase.setEstado(EstadoFase.PREPARADO);
		fase.setRevisadoPor(null);
		fase.setRevisadoEn(null);
		FaseHistorial historial = new FaseHistorial(faseId, anterior, EstadoFase.PREPARADO, null, usuarioId);
		historial.setRetirada(true);
		faseHistorialRepository.save(historial);
		actividadService.registrar(fase, TipoActividad.REVISION_DESHECHA);
		notificar(fase, usuarioId, m -> m.getRol().esSocio(), "volvió a revisión: ya no espera tu aprobación.");
		recalcularEstadoProyecto(fase.getProyectoId());
		return responder(fase);
	}

	/** El socio aprueba lo revisado. Terminal: el contenido queda bloqueado y no hay vuelta atrás. */
	@Transactional
	@Auditable(accion = "FASE_APROBADA")
	public FaseResponse aprobar(Long faseId, Long usuarioId) {
		Fase fase = obtenerFase(faseId);
		EstadoFase anterior = fase.getEstado();
		if (anterior != EstadoFase.REVISADO) {
			throw new TransicionInvalidaException(anterior, "aprobar");
		}
		verificarCondiciones(fase, CondicionDeFirma.Firma.APROBAR);
		fase.setEstado(EstadoFase.APROBADO);
		fase.setAprobadoPor(usuarioId);
		fase.setAprobadoEn(OffsetDateTime.now());
		fase.setComentarioObservacion(null);
		faseHistorialRepository.save(new FaseHistorial(faseId, anterior, EstadoFase.APROBADO, null, usuarioId));
		actividadService.registrar(fase, TipoActividad.FASE_APROBADA);
		notificar(fase, usuarioId, m -> true, "fue aprobada.");
		recalcularEstadoProyecto(fase.getProyectoId());
		return responder(fase);
	}

	/** Revisores y socio, desde Preparado o Revisado. Vuelve al equipo con el comentario a la vista. */
	@Transactional
	@Auditable(accion = "FASE_OBSERVADA")
	public FaseResponse observar(Long faseId, Long usuarioId, String comentario) {
		Fase fase = obtenerFase(faseId);
		EstadoFase anterior = fase.getEstado();
		if (anterior != EstadoFase.PREPARADO && anterior != EstadoFase.REVISADO) {
			throw new TransicionInvalidaException(anterior, "observar");
		}
		Long elaboradaPor = fase.getPreparadoPor();
		fase.setEstado(EstadoFase.OBSERVADO);
		fase.setObservadoPor(usuarioId);
		fase.setObservadoEn(OffsetDateTime.now());
		fase.setRevisadoPor(null);
		fase.setRevisadoEn(null);
		fase.setComentarioObservacion(comentario);
		faseHistorialRepository.save(new FaseHistorial(faseId, anterior, EstadoFase.OBSERVADO, comentario, usuarioId));
		actividadService.registrar(fase, TipoActividad.FASE_OBSERVADA, "comentario", comentario);
		// A quien la elaboró —que desde V37 puede tener cualquier rol— y al equipo operativo.
		notificar(
				fase,
				usuarioId,
				m -> m.getRol().esOperativo() || m.getUsuarioId().equals(elaboradaPor),
				"fue observada: " + comentario);
		recalcularEstadoProyecto(fase.getProyectoId());
		return responder(fase);
	}

	/**
	 * Retirar de revisión (2026-09-22): quien la marcó preparada por error la devuelve al estado que tenía, sin que un
	 * revisor tenga que observarla —observar exige un comentario y deja en el historial una revisión que no fue tal—.
	 * Solo desde PREPARADO: una vez revisada, el que la puede devolver es el revisor ({@link #deshacerRevision}).
	 *
	 * <p>El estado de destino se deriva de {@code comentarioObservacion} y no del historial: preparar nunca lo borra,
	 * observar siempre lo escribe y aprobar (terminal) es lo único que lo limpia. Así que si hay comentario, la
	 * sub-fase venía de una observación que todavía no se corrigió, y vuelve a OBSERVADO con esa observación a la
	 * vista; si no, vuelve a EN_PROCESO (V41: ya se trabajó en ella, no está "por iniciar"). Vale también para datos
	 * sembrados sin historial.
	 *
	 * <p>{@code preparadoPor}/{@code preparadoEn} se limpian: la sub-fase ya no está preparada. Quién la preparó y
	 * cuándo sigue en el historial.
	 */
	@Transactional
	@Auditable(accion = "FASE_RETIRADA")
	public FaseResponse retirar(Long faseId, Long usuarioId) {
		Fase fase = obtenerFase(faseId);
		EstadoFase anterior = fase.getEstado();
		if (anterior != EstadoFase.PREPARADO) {
			throw new TransicionInvalidaException(anterior, "retirar de revisión");
		}
		EstadoFase destino = fase.getComentarioObservacion() != null ? EstadoFase.OBSERVADO : EstadoFase.EN_PROCESO;
		fase.setEstado(destino);
		fase.setPreparadoPor(null);
		fase.setPreparadoEn(null);
		FaseHistorial historial = new FaseHistorial(faseId, anterior, destino, null, usuarioId);
		historial.setRetirada(true);
		faseHistorialRepository.save(historial);
		actividadService.registrar(fase, TipoActividad.FASE_RETIRADA);
		// Los revisores recibieron "espera tu revisión" al prepararla: sin este aviso la abrirían y la
		// encontrarían editable, sin saber por qué.
		notificar(fase, usuarioId, quienesRevisan(fase.getProyectoId()),
				"se retiró de revisión: el equipo sigue trabajando en ella.");
		recalcularEstadoProyecto(fase.getProyectoId());
		return responder(fase);
	}

	/**
	 * Un revisor o el socio le recuerda al equipo lo que falta preparar: las sub-fases por iniciar, en proceso y
	 * observadas (pedido de auditoría, 2026-09-30). Las que están en revisión no cuentan: ahí el que debe es el revisor.
	 */
	@Transactional
	@Auditable(accion = "RECORDATORIO_ENVIADO")
	public RecordatorioResponse recordarPendientes(Long proyectoId, String nombreRevisor) {
		List<String> pendientes = faseRepository.findByProyectoIdOrderByOrden(proyectoId).stream()
				.filter(f -> f.getEstado() == null
						|| f.getEstado() == EstadoFase.EN_PROCESO
						|| f.getEstado() == EstadoFase.OBSERVADO)
				.map(Fase::getCodigo)
				.toList();
		if (pendientes.isEmpty()) {
			return new RecordatorioResponse(proyectoId, pendientes, 0);
		}
		String mensaje = "Recordatorio de " + nombreRevisor + ": "
				+ (pendientes.size() == 1 ? "falta preparar la sub-fase " : "faltan preparar las sub-fases ")
				+ String.join(", ", pendientes) + ".";
		List<Long> operativos = proyectoMiembroRepository.findByProyectoId(proyectoId).stream()
				.filter(m -> m.getRol().esOperativo())
				.map(ProyectoMiembro::getUsuarioId)
				.toList();
		operativos.forEach(id -> notificacionService.notificar(id, proyectoId, null, mensaje));
		actividadService.registrar(proyectoId, null, TipoActividad.RECORDATORIO_ENVIADO, "subFases", pendientes.size());
		return new RecordatorioResponse(proyectoId, pendientes, operativos.size());
	}

	/**
	 * Bloquea la escritura de contenido en una sub-fase aprobada (HANDOFF.md §6 regla 4) y, desde V37, también en una
	 * revisada: lo que el socio aprueba tiene que ser lo que el revisor revisó. Para cambiar algo ya revisado, el
	 * revisor deshace la revisión o alguien la observa.
	 */
	public void validarNoAprobada(Long faseId) {
		validarEditable(obtenerFase(faseId));
	}

	/**
	 * Lo que llama todo servicio <b>antes de guardar</b> contenido de una sub-fase: valida que se pueda (como
	 * {@link #validarNoAprobada}) y, si estaba "Por iniciar", la pasa a EN_PROCESO, con quién la empezó en el historial
	 * (V41, pedido del autor). Una observada sigue observada: la observación tiene que quedar a la vista hasta que se
	 * vuelva a preparar. Lo que solo consulta sin guardar —las sugerencias de la IA— usa {@code validarNoAprobada}.
	 *
	 * <p>Va en la misma transacción que el guardado: si el guardado falla, la sub-fase no queda "en proceso".
	 */
	@Transactional
	public void registrarEdicion(Long faseId) {
		Fase fase = obtenerFase(faseId);
		validarEditable(fase);
		if (fase.getEstado() != null) {
			return;
		}
		fase.setEstado(EstadoFase.EN_PROCESO);
		Long usuarioId = usuarioAutenticado();
		if (usuarioId != null) {
			faseHistorialRepository.save(new FaseHistorial(faseId, null, EstadoFase.EN_PROCESO, null, usuarioId));
		}
		actividadService.registrar(fase, TipoActividad.FASE_INICIADA);
		recalcularEstadoProyecto(fase.getProyectoId());
	}

	/** Lo que el contenido de la sub-fase exige antes de esta firma (V48: las preguntas de la 3.1). */
	private void verificarCondiciones(Fase fase, CondicionDeFirma.Firma firma) {
		condicionesDeFirma.forEach(c -> c.verificar(fase, firma));
	}

	private static void validarEditable(Fase fase) {
		if (fase.getEstado() == EstadoFase.APROBADO || fase.getEstado() == EstadoFase.REVISADO) {
			throw new TransicionInvalidaException(fase.getEstado(), "editar contenido de");
		}
	}

	/** Quien está guardando. Los servicios de contenido no reciben el id: sale de la sesión. */
	private static Long usuarioAutenticado() {
		Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
		return autenticacion != null && autenticacion.getPrincipal() instanceof CustomUserDetails usuario
				? usuario.getUsuario().getId()
				: null;
	}

	/**
	 * A quién le llega "espera tu revisión": a los revisores de oficio (gerente y supervisor). Si el proyecto no tiene
	 * ninguno, al socio, que es entonces quien revisa: si no, nadie se enteraría de que hay algo para revisar.
	 */
	private Predicate<ProyectoMiembro> quienesRevisan(Long proyectoId) {
		boolean hayRevisor = proyectoMiembroRepository.findByProyectoId(proyectoId).stream()
				.anyMatch(m -> m.getRol().esRevisor());
		return hayRevisor ? m -> m.getRol().esRevisor() : m -> m.getRol().esSocio();
	}

	/** Avisa a los miembros que cumplen {@code a}, salvo a quien hizo la acción: ya sabe lo que hizo. */
	private void notificar(Fase fase, Long actor, Predicate<ProyectoMiembro> a, String queHizo) {
		String mensaje = "La fase " + fase.getCodigo() + " - " + fase.getNombre() + " " + queHizo;
		proyectoMiembroRepository.findByProyectoId(fase.getProyectoId()).stream()
				.filter(a)
				.filter(m -> !m.getUsuarioId().equals(actor))
				.forEach(m -> notificacionService.notificar(m.getUsuarioId(), fase.getProyectoId(), fase.getId(), mensaje));
	}

	private void recalcularEstadoProyecto(Long proyectoId) {
		List<Fase> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId);
		EstadoProyecto nuevo;
		if (fases.stream().allMatch(f -> f.getEstado() == null)) {
			nuevo = EstadoProyecto.POR_INICIAR;
		} else if (fases.stream().allMatch(f -> f.getEstado() == EstadoFase.APROBADO)) {
			nuevo = EstadoProyecto.TERMINADO;
		} else if (fases.stream()
				.anyMatch(f -> f.getEstado() == EstadoFase.PREPARADO || f.getEstado() == EstadoFase.REVISADO)) {
			nuevo = EstadoProyecto.EN_REVISION;
		} else {
			nuevo = EstadoProyecto.EN_PROCESO;
		}
		Proyecto proyecto = proyectoRepository.findById(proyectoId).orElseThrow();
		proyecto.setEstado(nuevo);
	}

	/** La fase con los nombres de quien firmó cada paso, para que la pantalla no tenga que buscarlos. */
	private FaseResponse responder(Fase fase) {
		Map<Long, String> nombres = nombres(
				Stream.of(fase.getPreparadoPor(), fase.getRevisadoPor(), fase.getAprobadoPor(), fase.getObservadoPor()));
		return FaseResponse.desde(fase, nombres::get);
	}

	private Map<Long, String> nombres(Stream<Long> ids) {
		List<Long> distintos = ids.filter(Objects::nonNull).distinct().toList();
		if (distintos.isEmpty()) {
			return Map.of();
		}
		return usuarioRepository.findAllById(distintos).stream()
				.collect(Collectors.toMap(Usuario::getId, Usuario::getNombre));
	}

	private Fase obtenerFase(Long id) {
		return faseRepository.findById(id).orElseThrow(() -> new FaseNoEncontradaException(id));
	}
}
