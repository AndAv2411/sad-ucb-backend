package bo.edu.ucb.saducb.modules.flujograma.service;

import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.common.exception.CicloAuditoriaNoEncontradoException;
import bo.edu.ucb.saducb.common.exception.FaseNoEncontradaException;
import bo.edu.ucb.saducb.common.exception.FlujogramaDesactualizadoException;
import bo.edu.ucb.saducb.modules.actividad.entity.TipoActividad;
import bo.edu.ucb.saducb.modules.actividad.service.ActividadProyectoService;
import bo.edu.ucb.saducb.modules.ciclo.dto.CicloAuditoriaResponse;
import bo.edu.ucb.saducb.modules.ciclo.entity.CicloAuditoria;
import bo.edu.ucb.saducb.modules.ciclo.repository.CicloAuditoriaRepository;
import bo.edu.ucb.saducb.modules.evidencia.entity.Evidencia;
import bo.edu.ucb.saducb.modules.evidencia.repository.EvidenciaRepository;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.modules.flujograma.dto.EntendimientoCicloRequest;
import bo.edu.ucb.saducb.modules.flujograma.dto.FlujogramaCicloResponse;
import bo.edu.ucb.saducb.modules.flujograma.dto.RevisarFlujogramaRequest;
import bo.edu.ucb.saducb.modules.flujograma.entity.EstadoFlujograma;
import bo.edu.ucb.saducb.modules.flujograma.entity.FlujogramaRevision;
import bo.edu.ucb.saducb.modules.flujograma.repository.FlujogramaRevisionRepository;
import bo.edu.ucb.saducb.modules.flujograma.service.FlujogramasDeLaFase.CicloConFlujograma;
import bo.edu.ucb.saducb.modules.notificacion.service.NotificacionService;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Aprobar o rechazar el flujograma de cada ciclo de la 3.2 (V63, pedido P8 de la presentación del 2026-10-13), como
 * las preguntas de la 3.1: gerente, supervisor o socio; rechazar exige motivo y le avisa a quien subió los archivos; se
 * puede aprobar directamente uno rechazado. Revisar no es editar contenido ({@code validarNoAprobada}, no
 * {@code registrarEdicion}): no pasa la sub-fase a «En proceso», pero con ella revisada o aprobada da 409.
 *
 * <p>La decisión se toma sobre los archivos que el revisor tiene a la vista: si no son los vigentes, 409 «Flujograma
 * desactualizado». Qué vale y qué no lo decide {@link FlujogramasDeLaFase}.
 */
@Service
public class FlujogramaRevisionService {

	private final FlujogramaRevisionRepository revisionRepository;
	private final FlujogramasDeLaFase flujogramas;
	private final FaseRepository faseRepository;
	private final FaseService faseService;
	private final CicloAuditoriaRepository cicloAuditoriaRepository;
	private final EvidenciaRepository evidenciaRepository;
	private final UsuarioRepository usuarioRepository;
	private final NotificacionService notificacionService;
	private final ActividadProyectoService actividadService;

	public FlujogramaRevisionService(
			FlujogramaRevisionRepository revisionRepository,
			FlujogramasDeLaFase flujogramas,
			FaseRepository faseRepository,
			FaseService faseService,
			CicloAuditoriaRepository cicloAuditoriaRepository,
			EvidenciaRepository evidenciaRepository,
			UsuarioRepository usuarioRepository,
			NotificacionService notificacionService,
			ActividadProyectoService actividadService) {
		this.revisionRepository = revisionRepository;
		this.flujogramas = flujogramas;
		this.faseRepository = faseRepository;
		this.faseService = faseService;
		this.cicloAuditoriaRepository = cicloAuditoriaRepository;
		this.evidenciaRepository = evidenciaRepository;
		this.usuarioRepository = usuarioRepository;
		this.notificacionService = notificacionService;
		this.actividadService = actividadService;
	}

	/** Los ciclos con flujogramas vigentes en la 3.2, por nombre, con su estado. */
	@Transactional(readOnly = true)
	public List<FlujogramaCicloResponse> listar(Long faseId) {
		List<CicloConFlujograma> ciclos = flujogramas.de(faseDeFlujogramas(faseId));
		Map<Long, String> nombres = nombres(ciclos.stream()
				.map(c -> c.revision().map(FlujogramaRevision::getRevisadoPor).orElse(null)));
		return ciclos.stream().map(c -> respuesta(c, nombres)).toList();
	}

	/**
	 * La narrativa del proceso y la prueba de recorrido de un ciclo (V70, NIA 315). Es contenido de la 3.2: lo escribe
	 * cualquier miembro, pasa la sub-fase a «En proceso» y con ella revisada o aprobada da 409
	 * ({@code registrarEdicion}). Si los textos cambian, la revisión del flujograma del ciclo se descarta y vuelve a
	 * pendiente, como con un archivo nuevo: el revisor aprobó un entendimiento que ya no es el mismo.
	 */
	@Transactional
	public CicloAuditoriaResponse guardarEntendimiento(Long faseId, Long cicloId, EntendimientoCicloRequest request) {
		Fase fase = faseDeFlujogramas(faseId);
		faseService.registrarEdicion(faseId);
		CicloAuditoria ciclo = cicloDelProyecto(fase, cicloId);
		if (request.version() != null && !Objects.equals(request.version(), ciclo.getEntendimientoActualizadoEn())) {
			throw new OptimisticLockingFailureException(
					"La versión enviada para el entendimiento del ciclo " + cicloId + " no coincide con la actual.");
		}
		String narrativa = sinVacio(request.narrativaProceso());
		String prueba = sinVacio(request.pruebaRecorrido());
		if (Objects.equals(narrativa, ciclo.getNarrativaProceso()) && Objects.equals(prueba, ciclo.getPruebaRecorrido())) {
			return CicloAuditoriaResponse.desde(ciclo);
		}
		ciclo.setNarrativaProceso(narrativa);
		ciclo.setPruebaRecorrido(prueba);
		// En microsegundos, que es lo que guarda Postgres: así la versión devuelta es la que el próximo PUT va a comparar.
		ciclo.setEntendimientoActualizadoEn(OffsetDateTime.now().truncatedTo(ChronoUnit.MICROS));
		cicloAuditoriaRepository.saveAndFlush(ciclo);
		revisionRepository.findByFaseIdAndCicloId(faseId, cicloId).ifPresent(r -> {
			revisionRepository.delete(r);
			revisionRepository.flush();
		});
		return CicloAuditoriaResponse.desde(ciclo);
	}

	@Transactional
	public FlujogramaCicloResponse aprobar(Long faseId, Long cicloId, RevisarFlujogramaRequest request) {
		return revisar(faseId, cicloId, request.evidenciaIds(), request.entendimientoVersion(), EstadoFlujograma.APROBADO,
				null);
	}

	@Transactional
	public FlujogramaCicloResponse rechazar(Long faseId, Long cicloId, RevisarFlujogramaRequest request) {
		if (request.motivo() == null || request.motivo().isBlank()) {
			throw new CampoInvalidoException("motivo", "escribe por qué se rechaza el flujograma");
		}
		return revisar(faseId, cicloId, request.evidenciaIds(), request.entendimientoVersion(), EstadoFlujograma.RECHAZADO,
				request.motivo().strip());
	}

	private FlujogramaCicloResponse revisar(
			Long faseId,
			Long cicloId,
			List<Long> vistos,
			OffsetDateTime entendimientoVisto,
			EstadoFlujograma estado,
			String motivo) {
		Fase fase = faseDeFlujogramas(faseId);
		faseService.validarNoAprobada(faseId);
		CicloAuditoria delProyecto = cicloDelProyecto(fase, cicloId);
		// V70: si el revisor dice qué entendimiento tiene a la vista y ya cambió, decide sobre otra cosa.
		if (entendimientoVisto != null && !Objects.equals(entendimientoVisto, delProyecto.getEntendimientoActualizadoEn())) {
			throw new FlujogramaDesactualizadoException();
		}
		CicloConFlujograma ciclo = flujogramas.de(fase).stream()
				.filter(c -> c.cicloId().equals(cicloId))
				.findFirst()
				.orElseThrow(() -> new CampoInvalidoException("cicloId", "el ciclo no tiene flujogramas en la 3.2"));
		if (!new HashSet<>(vistos).equals(new HashSet<>(ciclo.evidenciaIds()))) {
			throw new FlujogramaDesactualizadoException();
		}

		Usuario revisor = usuarioAutenticado();
		FlujogramaRevision revision = revisionRepository.findByFaseIdAndCicloId(faseId, cicloId).orElseGet(() -> {
			FlujogramaRevision nueva = new FlujogramaRevision();
			nueva.setFaseId(faseId);
			nueva.setCicloId(cicloId);
			return nueva;
		});
		revision.setEstado(estado);
		revision.setMotivo(motivo);
		revision.setEvidenciaIds(ciclo.evidenciaIds());
		revision.setRevisadoPor(revisor.getId());
		revision.setRevisadoEn(OffsetDateTime.now());
		try {
			revisionRepository.saveAndFlush(revision);
		} catch (DataIntegrityViolationException ex) {
			// uq_flujograma_revision: otro revisor decidió sobre el mismo ciclo en el mismo instante.
			throw new OptimisticLockingFailureException("Otra persona revisó este flujograma al mismo tiempo", ex);
		}

		if (estado == EstadoFlujograma.APROBADO) {
			actividadService.registrar(fase, TipoActividad.FLUJOGRAMA_APROBADO, "ciclo", ciclo.cicloNombre());
		} else {
			actividadService.registrar(fase, TipoActividad.FLUJOGRAMA_RECHAZADO,
					"ciclo", ciclo.cicloNombre(), "motivo", motivo);
			avisarRechazo(fase, ciclo, revisor, motivo);
		}
		CicloConFlujograma decidido = new CicloConFlujograma(
				ciclo.cicloId(), ciclo.cicloNombre(), ciclo.evidenciaIds(), Optional.of(revision), estado);
		return respuesta(decidido, nombres(Stream.of(revisor.getId())));
	}

	/** A quienes subieron los flujogramas vigentes del ciclo, para que los corrijan; no al revisor, que ya lo sabe. */
	private void avisarRechazo(Fase fase, CicloConFlujograma ciclo, Usuario revisor, String motivo) {
		evidenciaRepository.findAllById(ciclo.evidenciaIds()).stream()
				.map(Evidencia::getSubidoPor)
				.filter(autor -> !autor.equals(revisor.getId()))
				.distinct()
				.forEach(autor -> notificacionService.notificar(
						autor,
						fase.getProyectoId(),
						fase.getId(),
						revisor.getNombre() + " rechazó el flujograma de " + ciclo.cicloNombre() + " (3.2): " + motivo));
	}

	private CicloAuditoria cicloDelProyecto(Fase fase, Long cicloId) {
		return cicloAuditoriaRepository.findById(cicloId)
				.filter(c -> c.getProyectoId().equals(fase.getProyectoId()))
				.orElseThrow(() -> new CicloAuditoriaNoEncontradoException(cicloId));
	}

	private static String sinVacio(String texto) {
		return texto == null || texto.isBlank() ? null : texto.strip();
	}

	private Fase faseDeFlujogramas(Long faseId) {
		Fase fase = faseRepository.findById(faseId).orElseThrow(() -> new FaseNoEncontradaException(faseId));
		if (!FlujogramasDeLaFase.CODIGO_FASE.equals(fase.getCodigo())) {
			throw new CampoInvalidoException("faseId", "los flujogramas se revisan en la 3.2");
		}
		return fase;
	}

	private static FlujogramaCicloResponse respuesta(CicloConFlujograma c, Map<Long, String> nombres) {
		FlujogramaRevision r = c.revision().orElse(null);
		return new FlujogramaCicloResponse(
				c.cicloId(),
				c.cicloNombre(),
				c.evidenciaIds(),
				c.estado(),
				r == null ? null : r.getMotivo(),
				r == null ? null : r.getRevisadoPor(),
				r == null ? null : nombres.get(r.getRevisadoPor()),
				r == null ? null : r.getRevisadoEn());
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
