package bo.edu.ucb.saducb.modules.hallazgo.service;

import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.common.exception.HallazgoNoEncontradoException;
import bo.edu.ucb.saducb.common.exception.HallazgoRechazadoException;
import bo.edu.ucb.saducb.modules.actividad.entity.TipoActividad;
import bo.edu.ucb.saducb.modules.actividad.service.ActividadProyectoService;
import bo.edu.ucb.saducb.modules.hallazgo.dto.ArchivoHallazgoResponse;
import bo.edu.ucb.saducb.modules.hallazgo.dto.HallazgoRequest;
import bo.edu.ucb.saducb.modules.hallazgo.dto.HallazgoResponse;
import bo.edu.ucb.saducb.modules.hallazgo.dto.RevisarHallazgoRequest;
import bo.edu.ucb.saducb.modules.hallazgo.entity.EstadoHallazgo;
import bo.edu.ucb.saducb.modules.hallazgo.entity.Hallazgo;
import bo.edu.ucb.saducb.modules.hallazgo.repository.HallazgoRepository;
import bo.edu.ucb.saducb.modules.notificacion.service.NotificacionService;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Los hallazgos del proyecto. Desde V64 (P5 de la presentación del 2026-10-13) se revisan como las preguntas de la 3.1:
 *
 * <ul>
 *   <li>Cualquier miembro los escribe, edita y borra; gerente, supervisor o socio los aceptan o los rechazan con motivo
 *       (a quien lo escribió le llega un aviso).
 *   <li>Editar el texto de uno aceptado lo vuelve a pendiente: lo aceptado era otro texto.
 *   <li>Un <b>rechazado queda como registro</b>: no se edita ni se borra (409). Un revisor puede aceptarlo después; si
 *       hay que corregirlo, se registra otro. Tampoco va a la IA ({@code ContextoDelProyecto}).
 * </ul>
 *
 * Cada cambio lleva la versión que se leyó ({@code actualizado_en}); al editar es opcional, al revisar obligatoria.
 */
@Service
public class HallazgoService {

	private final HallazgoRepository hallazgoRepository;
	private final ActividadProyectoService actividadService;
	private final NotificacionService notificacionService;
	private final UsuarioRepository usuarioRepository;
	private final HallazgoArchivoService archivoService;

	@PersistenceContext
	private EntityManager entityManager;

	public HallazgoService(
			HallazgoRepository hallazgoRepository,
			ActividadProyectoService actividadService,
			NotificacionService notificacionService,
			UsuarioRepository usuarioRepository,
			HallazgoArchivoService archivoService) {
		this.hallazgoRepository = hallazgoRepository;
		this.actividadService = actividadService;
		this.notificacionService = notificacionService;
		this.usuarioRepository = usuarioRepository;
		this.archivoService = archivoService;
	}

	@Transactional(readOnly = true)
	public List<HallazgoResponse> listar(Long proyectoId) {
		List<Hallazgo> hallazgos = hallazgoRepository.findByProyectoIdOrderByCreadoEnDesc(proyectoId);
		Map<Long, String> nombres = nombres(hallazgos.stream().map(Hallazgo::getRevisadoPor));
		Map<Long, List<ArchivoHallazgoResponse>> archivos =
				archivoService.archivosDe(hallazgos.stream().map(Hallazgo::getId).toList());
		return hallazgos.stream()
				.map(h -> HallazgoResponse.desde(h, nombres::get, archivos.getOrDefault(h.getId(), List.of())))
				.toList();
	}

	@Transactional
	public HallazgoResponse crear(Long proyectoId, HallazgoRequest request, Long usuarioId) {
		Hallazgo h = new Hallazgo();
		h.setProyectoId(proyectoId);
		h.setCreadoPor(usuarioId);
		copiarCampos(h, request);
		HallazgoResponse respuesta = guardar(h);
		actividadService.registrar(proyectoId, null, TipoActividad.HALLAZGO_CREADO, "condicion", h.getCondicion());
		return respuesta;
	}

	@Transactional
	public HallazgoResponse actualizar(Long hallazgoId, HallazgoRequest request) {
		Hallazgo h = obtenerHallazgo(hallazgoId);
		if (h.getEstado() == EstadoHallazgo.RECHAZADO) {
			throw new HallazgoRechazadoException("editar");
		}
		compararVersion(h, request.version());
		boolean cambio = !Objects.equals(h.getCondicion(), request.condicion())
				|| !Objects.equals(h.getCriterio(), request.criterio())
				|| !Objects.equals(h.getCausa(), request.causa())
				|| !Objects.equals(h.getEfecto(), request.efecto())
				|| !Objects.equals(h.getRecomendacion(), request.recomendacion())
				|| h.getImpacto() != request.impacto()
				|| h.isDebilidadControlInterno() != Boolean.TRUE.equals(request.debilidadControlInterno());
		copiarCampos(h, request);
		if (cambio && h.getEstado() == EstadoHallazgo.ACEPTADO) {
			h.volverAPendiente();
		}
		return guardar(h);
	}

	@Transactional
	public void eliminar(Long hallazgoId) {
		Hallazgo h = obtenerHallazgo(hallazgoId);
		if (h.getEstado() == EstadoHallazgo.RECHAZADO) {
			throw new HallazgoRechazadoException("borrar");
		}
		actividadService.registrar(h.getProyectoId(), null, TipoActividad.HALLAZGO_BORRADO, "condicion", h.getCondicion());
		archivoService.alBorrar(h);
		hallazgoRepository.delete(h);
	}

	/** También desde rechazado, si se rechazó por error. */
	@Transactional
	public HallazgoResponse aceptar(Long hallazgoId, RevisarHallazgoRequest request) {
		Hallazgo h = obtenerHallazgo(hallazgoId);
		compararVersion(h, request.version());
		h.setEstado(EstadoHallazgo.ACEPTADO);
		h.setMotivoRechazo(null);
		h.setRevisadoPor(usuarioAutenticado().getId());
		h.setRevisadoEn(OffsetDateTime.now());
		HallazgoResponse respuesta = guardar(h);
		actividadService.registrar(h.getProyectoId(), null, TipoActividad.HALLAZGO_ACEPTADO, "condicion", h.getCondicion());
		return respuesta;
	}

	@Transactional
	public HallazgoResponse rechazar(Long hallazgoId, RevisarHallazgoRequest request) {
		if (request.motivo() == null || request.motivo().isBlank()) {
			throw new CampoInvalidoException("motivo", "escribe por qué se rechaza el hallazgo");
		}
		Hallazgo h = obtenerHallazgo(hallazgoId);
		compararVersion(h, request.version());
		Usuario revisor = usuarioAutenticado();
		h.setEstado(EstadoHallazgo.RECHAZADO);
		h.setMotivoRechazo(request.motivo().strip());
		h.setRevisadoPor(revisor.getId());
		h.setRevisadoEn(OffsetDateTime.now());
		HallazgoResponse respuesta = guardar(h);
		actividadService.registrar(h.getProyectoId(), null, TipoActividad.HALLAZGO_RECHAZADO,
				"condicion", h.getCondicion(), "motivo", h.getMotivoRechazo());
		// A quien lo escribió; si lo rechazó quien lo escribió, ya lo sabe.
		if (!h.getCreadoPor().equals(revisor.getId())) {
			notificacionService.notificar(
					h.getCreadoPor(),
					h.getProyectoId(),
					null,
					revisor.getNombre() + " rechazó un hallazgo que registraste: " + h.getMotivoRechazo());
		}
		return respuesta;
	}

	/**
	 * Guarda y relee: Postgres redondea {@code actualizado_en} a microsegundos, y la versión devuelta tiene que ser la
	 * que el próximo PUT va a comparar (como en {@code PreguntaCuestionarioService}).
	 */
	private HallazgoResponse guardar(Hallazgo h) {
		hallazgoRepository.saveAndFlush(h);
		entityManager.refresh(h);
		return HallazgoResponse.desde(h, nombres(Stream.of(h.getRevisadoPor()))::get,
				archivoService.archivosDe(List.of(h.getId())).getOrDefault(h.getId(), List.of()));
	}

	private static void compararVersion(Hallazgo h, OffsetDateTime version) {
		if (version != null && !Objects.equals(version, h.getActualizadoEn())) {
			throw new OptimisticLockingFailureException(
					"La versión enviada para el hallazgo " + h.getId() + " no coincide con la actual.");
		}
	}

	private void copiarCampos(Hallazgo h, HallazgoRequest request) {
		h.setCondicion(request.condicion());
		h.setCriterio(request.criterio());
		h.setCausa(request.causa());
		h.setEfecto(request.efecto());
		h.setRecomendacion(request.recomendacion());
		h.setImpacto(request.impacto());
		h.setDebilidadControlInterno(Boolean.TRUE.equals(request.debilidadControlInterno()));
	}

	private Hallazgo obtenerHallazgo(Long id) {
		return hallazgoRepository.findById(id).orElseThrow(() -> new HallazgoNoEncontradoException(id));
	}

	private Map<Long, String> nombres(Stream<Long> ids) {
		List<Long> distintos = ids.filter(Objects::nonNull).distinct().toList();
		if (distintos.isEmpty()) {
			return Map.of();
		}
		return usuarioRepository.findAllById(distintos).stream()
				.collect(Collectors.toMap(Usuario::getId, Usuario::getNombre));
	}

	private static Usuario usuarioAutenticado() {
		Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
		if (autenticacion != null && autenticacion.getPrincipal() instanceof CustomUserDetails usuario) {
			return usuario.getUsuario();
		}
		throw new AccessDeniedException("Sin sesión");
	}
}
