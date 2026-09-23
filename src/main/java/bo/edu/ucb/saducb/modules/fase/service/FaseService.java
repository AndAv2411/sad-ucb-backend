package bo.edu.ucb.saducb.modules.fase.service;

import bo.edu.ucb.saducb.common.audit.Auditable;
import bo.edu.ucb.saducb.common.exception.FaseNoEncontradaException;
import bo.edu.ucb.saducb.common.exception.TransicionInvalidaException;
import bo.edu.ucb.saducb.modules.fase.dto.FaseHistorialResponse;
import bo.edu.ucb.saducb.modules.fase.dto.FaseResponse;
import bo.edu.ucb.saducb.modules.fase.dto.FaseResumenResponse;
import bo.edu.ucb.saducb.modules.fase.entity.EstadoFase;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.entity.FaseHistorial;
import bo.edu.ucb.saducb.modules.fase.repository.FaseHistorialRepository;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.notificacion.service.NotificacionService;
import bo.edu.ucb.saducb.modules.proyecto.entity.EstadoProyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoMiembroRepository;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoRepository;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FaseService {

	private final FaseRepository faseRepository;
	private final FaseHistorialRepository faseHistorialRepository;
	private final ProyectoRepository proyectoRepository;
	private final ProyectoMiembroRepository proyectoMiembroRepository;
	private final NotificacionService notificacionService;

	public FaseService(
			FaseRepository faseRepository,
			FaseHistorialRepository faseHistorialRepository,
			ProyectoRepository proyectoRepository,
			ProyectoMiembroRepository proyectoMiembroRepository,
			NotificacionService notificacionService) {
		this.faseRepository = faseRepository;
		this.faseHistorialRepository = faseHistorialRepository;
		this.proyectoRepository = proyectoRepository;
		this.proyectoMiembroRepository = proyectoMiembroRepository;
		this.notificacionService = notificacionService;
	}

	public FaseResponse obtener(Long id) {
		return FaseResponse.desde(obtenerFase(id));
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
		return faseHistorialRepository.findByFaseIdOrderByCreadoEnDesc(id).stream()
				.map(FaseHistorialResponse::desde)
				.toList();
	}

	@Transactional
	@Auditable(accion = "FASE_PREPARADA")
	public FaseResponse preparar(Long faseId, Long usuarioId) {
		Fase fase = obtenerFase(faseId);
		EstadoFase anterior = fase.getEstado();
		if (anterior != null && anterior != EstadoFase.OBSERVADO) {
			throw new TransicionInvalidaException(anterior, "preparar");
		}
		fase.setEstado(EstadoFase.PREPARADO);
		fase.setPreparadoPor(usuarioId);
		fase.setPreparadoEn(OffsetDateTime.now());
		faseHistorialRepository.save(new FaseHistorial(faseId, anterior, EstadoFase.PREPARADO, null, usuarioId));
		notificarRevisores(
				fase.getProyectoId(),
				faseId,
				"La fase " + fase.getCodigo() + " - " + fase.getNombre() + " fue preparada y espera tu revisión.");
		recalcularEstadoProyecto(fase.getProyectoId());
		return FaseResponse.desde(fase);
	}

	@Transactional
	@Auditable(accion = "FASE_APROBADA")
	public FaseResponse aprobar(Long faseId, Long usuarioId) {
		Fase fase = obtenerFase(faseId);
		EstadoFase anterior = fase.getEstado();
		if (anterior != EstadoFase.PREPARADO) {
			throw new TransicionInvalidaException(anterior, "aprobar");
		}
		fase.setEstado(EstadoFase.APROBADO);
		fase.setRevisadoPor(usuarioId);
		fase.setRevisadoEn(OffsetDateTime.now());
		fase.setComentarioObservacion(null);
		faseHistorialRepository.save(new FaseHistorial(faseId, anterior, EstadoFase.APROBADO, null, usuarioId));
		notificarOperativos(
				fase.getProyectoId(), faseId, "La fase " + fase.getCodigo() + " - " + fase.getNombre() + " fue aprobada.");
		recalcularEstadoProyecto(fase.getProyectoId());
		return FaseResponse.desde(fase);
	}

	@Transactional
	@Auditable(accion = "FASE_OBSERVADA")
	public FaseResponse observar(Long faseId, Long usuarioId, String comentario) {
		Fase fase = obtenerFase(faseId);
		EstadoFase anterior = fase.getEstado();
		if (anterior != EstadoFase.PREPARADO) {
			throw new TransicionInvalidaException(anterior, "observar");
		}
		fase.setEstado(EstadoFase.OBSERVADO);
		fase.setRevisadoPor(usuarioId);
		fase.setRevisadoEn(OffsetDateTime.now());
		fase.setComentarioObservacion(comentario);
		faseHistorialRepository.save(new FaseHistorial(faseId, anterior, EstadoFase.OBSERVADO, comentario, usuarioId));
		notificarOperativos(
				fase.getProyectoId(),
				faseId,
				"La fase " + fase.getCodigo() + " - " + fase.getNombre() + " fue observada: " + comentario);
		recalcularEstadoProyecto(fase.getProyectoId());
		return FaseResponse.desde(fase);
	}

	/**
	 * Retirar de revisión (2026-09-22): el operativo que la marcó preparada por error la devuelve al
	 * estado que tenía, sin que un revisor tenga que observarla —observar exige un comentario y deja en
	 * el historial una revisión que no fue tal—. Solo desde PREPARADO: APROBADO sigue siendo terminal.
	 *
	 * <p>El estado de destino se deriva de {@code comentarioObservacion} y no del historial: preparar
	 * nunca lo borra, observar siempre lo escribe y aprobar (terminal) es lo único que lo limpia. Así que
	 * si hay comentario, la sub-fase venía de una observación que todavía no se corrigió, y vuelve a
	 * OBSERVADO con esa observación a la vista; si no, vuelve a "Por iniciar". Vale también para datos
	 * sembrados sin historial.
	 *
	 * <p>{@code preparadoPor}/{@code preparadoEn} se limpian: la sub-fase ya no está preparada. Quién
	 * la preparó y cuándo sigue en el historial.
	 */
	@Transactional
	@Auditable(accion = "FASE_RETIRADA")
	public FaseResponse retirar(Long faseId, Long usuarioId) {
		Fase fase = obtenerFase(faseId);
		EstadoFase anterior = fase.getEstado();
		if (anterior != EstadoFase.PREPARADO) {
			throw new TransicionInvalidaException(anterior, "retirar de revisión");
		}
		EstadoFase destino = fase.getComentarioObservacion() != null ? EstadoFase.OBSERVADO : null;
		fase.setEstado(destino);
		fase.setPreparadoPor(null);
		fase.setPreparadoEn(null);
		FaseHistorial historial = new FaseHistorial(faseId, anterior, destino, null, usuarioId);
		historial.setRetirada(true);
		faseHistorialRepository.save(historial);
		// Los revisores recibieron "espera tu revisión" al prepararla: sin este aviso la abrirían y la
		// encontrarían editable, sin saber por qué.
		notificarRevisores(
				fase.getProyectoId(),
				faseId,
				"La fase " + fase.getCodigo() + " - " + fase.getNombre()
						+ " se retiró de revisión: el equipo operativo sigue trabajando en ella.");
		recalcularEstadoProyecto(fase.getProyectoId());
		return FaseResponse.desde(fase);
	}

	/** Para que Sprint 4 bloquee escritura de contenido sobre una fase ya aprobada (HANDOFF.md §6 regla 4). */
	public void validarNoAprobada(Long faseId) {
		Fase fase = obtenerFase(faseId);
		if (fase.getEstado() == EstadoFase.APROBADO) {
			throw new TransicionInvalidaException(fase.getEstado(), "editar contenido de");
		}
	}

	private void notificarRevisores(Long proyectoId, Long faseId, String mensaje) {
		proyectoMiembroRepository.findByProyectoId(proyectoId).stream()
				.filter(m -> m.getRol().esRevisor())
				.forEach(m -> notificacionService.notificar(m.getUsuarioId(), proyectoId, faseId, mensaje));
	}

	private void notificarOperativos(Long proyectoId, Long faseId, String mensaje) {
		proyectoMiembroRepository.findByProyectoId(proyectoId).stream()
				.filter(m -> m.getRol().esOperativo())
				.forEach(m -> notificacionService.notificar(m.getUsuarioId(), proyectoId, faseId, mensaje));
	}

	private void recalcularEstadoProyecto(Long proyectoId) {
		List<Fase> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId);
		EstadoProyecto nuevo;
		if (fases.stream().allMatch(f -> f.getEstado() == null)) {
			nuevo = EstadoProyecto.POR_INICIAR;
		} else if (fases.stream().allMatch(f -> f.getEstado() == EstadoFase.APROBADO)) {
			nuevo = EstadoProyecto.TERMINADO;
		} else if (fases.stream().anyMatch(f -> f.getEstado() == EstadoFase.PREPARADO)) {
			nuevo = EstadoProyecto.EN_REVISION;
		} else {
			nuevo = EstadoProyecto.EN_PROCESO;
		}
		Proyecto proyecto = proyectoRepository.findById(proyectoId).orElseThrow();
		proyecto.setEstado(nuevo);
	}

	private Fase obtenerFase(Long id) {
		return faseRepository.findById(id).orElseThrow(() -> new FaseNoEncontradaException(id));
	}
}
