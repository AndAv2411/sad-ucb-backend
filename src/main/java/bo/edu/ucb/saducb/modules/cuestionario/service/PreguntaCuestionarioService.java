package bo.edu.ucb.saducb.modules.cuestionario.service;

import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.common.exception.FaseNoEncontradaException;
import bo.edu.ucb.saducb.common.exception.PreguntaNoEncontradaException;
import bo.edu.ucb.saducb.modules.ciclo.repository.CicloAuditoriaRepository;
import bo.edu.ucb.saducb.modules.cuestionario.dto.PreguntaCuestionarioRequest;
import bo.edu.ucb.saducb.modules.cuestionario.dto.PreguntaCuestionarioResponse;
import bo.edu.ucb.saducb.modules.cuestionario.dto.RevisarPreguntaRequest;
import bo.edu.ucb.saducb.modules.cuestionario.entity.EstadoPregunta;
import bo.edu.ucb.saducb.modules.cuestionario.entity.PreguntaCuestionario;
import bo.edu.ucb.saducb.modules.cuestionario.repository.PreguntaCuestionarioRepository;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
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
	private final FaseRepository faseRepository;
	private final FaseService faseService;
	private final CicloAuditoriaRepository cicloAuditoriaRepository;
	private final UsuarioRepository usuarioRepository;
	private final NotificacionService notificacionService;

	@PersistenceContext
	private EntityManager entityManager;

	public PreguntaCuestionarioService(
			PreguntaCuestionarioRepository preguntaRepository,
			FaseRepository faseRepository,
			FaseService faseService,
			CicloAuditoriaRepository cicloAuditoriaRepository,
			UsuarioRepository usuarioRepository,
			NotificacionService notificacionService) {
		this.preguntaRepository = preguntaRepository;
		this.faseRepository = faseRepository;
		this.faseService = faseService;
		this.cicloAuditoriaRepository = cicloAuditoriaRepository;
		this.usuarioRepository = usuarioRepository;
		this.notificacionService = notificacionService;
	}

	@Transactional(readOnly = true)
	public List<PreguntaCuestionarioResponse> listar(Long faseId) {
		obtenerFase(faseId);
		List<PreguntaCuestionario> preguntas = preguntaRepository.findByFaseIdOrderByCreadoEnAscIdAsc(faseId);
		Map<Long, String> nombres = nombres(preguntas.stream()
				.flatMap(p -> Stream.of(p.getCreadoPor(), p.getRevisadoPor())));
		return preguntas.stream().map(p -> PreguntaCuestionarioResponse.desde(p, nombres::get)).toList();
	}

	@Transactional
	public PreguntaCuestionarioResponse crear(Long faseId, PreguntaCuestionarioRequest request) {
		Fase fase = obtenerFase(faseId);
		if (!FirmasDelCuestionario.CODIGO_FASE.equals(fase.getCodigo())) {
			throw new CampoInvalidoException("faseId", "las preguntas del cuestionario son de la sub-fase 3.1");
		}
		if (request.cicloId() == null) {
			throw new CampoInvalidoException("cicloId", "elige el ciclo de la pregunta");
		}
		validarCiclo(fase, request.cicloId());
		faseService.registrarEdicion(faseId);
		PreguntaCuestionario p = new PreguntaCuestionario();
		p.setFaseId(faseId);
		p.setCicloId(request.cicloId());
		p.setTexto(request.texto().strip());
		p.setCreadoPor(usuarioAutenticado().getId());
		return guardar(p);
	}

	@Transactional
	public PreguntaCuestionarioResponse actualizar(Long preguntaId, PreguntaCuestionarioRequest request) {
		PreguntaCuestionario p = obtenerPregunta(preguntaId);
		faseService.registrarEdicion(p.getFaseId());
		compararVersion(p, request.version());
		String texto = request.texto().strip();
		if (!texto.equals(p.getTexto())) {
			p.setTexto(texto);
			p.volverAPendiente();
		}
		return guardar(p);
	}

	@Transactional
	public void eliminar(Long preguntaId) {
		PreguntaCuestionario p = obtenerPregunta(preguntaId);
		faseService.registrarEdicion(p.getFaseId());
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
		return guardar(p);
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
		// A quien la escribió, para que la corrija; si la rechazó quien la escribió, ya lo sabe.
		if (!p.getCreadoPor().equals(revisor.getId())) {
			Fase fase = obtenerFase(p.getFaseId());
			notificacionService.notificar(
					p.getCreadoPor(),
					fase.getProyectoId(),
					fase.getId(),
					revisor.getNombre() + " rechazó una pregunta del cuestionario de " + p.getCicloNombre()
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

	private static void compararVersion(PreguntaCuestionario p, OffsetDateTime version) {
		if (version != null && !Objects.equals(version, p.getActualizadoEn())) {
			throw new OptimisticLockingFailureException(
					"La versión enviada para la pregunta " + p.getId() + " no coincide con la actual.");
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
