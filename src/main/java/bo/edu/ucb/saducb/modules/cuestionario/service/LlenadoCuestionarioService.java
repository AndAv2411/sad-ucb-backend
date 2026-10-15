package bo.edu.ucb.saducb.modules.cuestionario.service;

import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.common.exception.PreguntaNoEncontradaException;
import bo.edu.ucb.saducb.modules.ciclo.entity.CicloAuditoria;
import bo.edu.ucb.saducb.modules.ciclo.repository.CicloAuditoriaRepository;
import bo.edu.ucb.saducb.modules.cuestionario.dto.LlenadoCuestionarioResponse;
import bo.edu.ucb.saducb.modules.cuestionario.dto.ObservacionCuestionarioRequest;
import bo.edu.ucb.saducb.modules.cuestionario.dto.ObservacionCuestionarioResponse;
import bo.edu.ucb.saducb.modules.cuestionario.dto.RespuestaCuestionarioRequest;
import bo.edu.ucb.saducb.modules.cuestionario.dto.RespuestaCuestionarioResponse;
import bo.edu.ucb.saducb.modules.cuestionario.entity.CuestionarioObservacion;
import bo.edu.ucb.saducb.modules.cuestionario.entity.CuestionarioRespuesta;
import bo.edu.ucb.saducb.modules.cuestionario.entity.CuestionarioSeccion;
import bo.edu.ucb.saducb.modules.cuestionario.entity.EstadoPregunta;
import bo.edu.ucb.saducb.modules.cuestionario.entity.PreguntaCuestionario;
import bo.edu.ucb.saducb.modules.cuestionario.repository.CuestionarioObservacionRepository;
import bo.edu.ucb.saducb.modules.cuestionario.repository.CuestionarioRespuestaRepository;
import bo.edu.ucb.saducb.modules.cuestionario.repository.CuestionarioSeccionRepository;
import bo.edu.ucb.saducb.modules.cuestionario.repository.PreguntaCuestionarioRepository;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoRepository;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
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
 * El llenado del cuestionario de la 3.1 (V62, pedido P7 de la presentación del 2026-10-13).
 *
 * <ul>
 *   <li>Cada pregunta <b>aprobada</b> se responde Sí, No o No aplica; responder otra es un 400. Responder {@code null}
 *       borra la respuesta (eso sí se puede siempre).
 *   <li>Cada grupo del cuestionario (una sección, o las sin sección) cierra con un espacio de observaciones; un texto
 *       vacío lo borra.
 *   <li>Es contenido de la 3.1 ({@code registrarEdicion}): cualquier miembro, y nada con la sub-fase revisada o
 *       aprobada. No va a la bitácora: una entrada por respuesta la llenaría.
 *   <li>Editar el texto de una pregunta borra su respuesta (lo hace {@code PreguntaCuestionarioService}); rechazarla y
 *       volver a aprobarla sin cambiar el texto la conserva. Reordenar no la toca: es de la pregunta.
 * </ul>
 */
@Service
public class LlenadoCuestionarioService {

	private final CuestionarioRespuestaRepository respuestaRepository;
	private final CuestionarioObservacionRepository observacionRepository;
	private final PreguntaCuestionarioRepository preguntaRepository;
	private final CuestionarioSeccionRepository seccionRepository;
	private final PreguntaCuestionarioService preguntaService;
	private final CicloAuditoriaRepository cicloAuditoriaRepository;
	private final ProyectoRepository proyectoRepository;
	private final FaseService faseService;
	private final UsuarioRepository usuarioRepository;
	private final CuestionarioLlenadoDocx docx;

	@PersistenceContext
	private EntityManager entityManager;

	public LlenadoCuestionarioService(
			CuestionarioRespuestaRepository respuestaRepository,
			CuestionarioObservacionRepository observacionRepository,
			PreguntaCuestionarioRepository preguntaRepository,
			CuestionarioSeccionRepository seccionRepository,
			PreguntaCuestionarioService preguntaService,
			CicloAuditoriaRepository cicloAuditoriaRepository,
			ProyectoRepository proyectoRepository,
			FaseService faseService,
			UsuarioRepository usuarioRepository,
			CuestionarioLlenadoDocx docx) {
		this.respuestaRepository = respuestaRepository;
		this.observacionRepository = observacionRepository;
		this.preguntaRepository = preguntaRepository;
		this.seccionRepository = seccionRepository;
		this.preguntaService = preguntaService;
		this.cicloAuditoriaRepository = cicloAuditoriaRepository;
		this.proyectoRepository = proyectoRepository;
		this.faseService = faseService;
		this.usuarioRepository = usuarioRepository;
		this.docx = docx;
	}

	@Transactional(readOnly = true)
	public LlenadoCuestionarioResponse obtener(Long faseId) {
		preguntaService.faseDelCuestionario(faseId, null);
		List<CuestionarioRespuesta> respuestas = respuestaRepository.findByFaseId(faseId);
		List<CuestionarioObservacion> observaciones = observacionRepository.findByFaseId(faseId);
		Map<Long, String> nombres = nombres(Stream.concat(
				respuestas.stream().map(CuestionarioRespuesta::getRespondidoPor),
				observaciones.stream().map(CuestionarioObservacion::getActualizadoPor)));
		return new LlenadoCuestionarioResponse(
				respuestas.stream().map(r -> RespuestaCuestionarioResponse.desde(r, nombres::get)).toList(),
				observaciones.stream().map(o -> ObservacionCuestionarioResponse.desde(o, nombres::get)).toList());
	}

	@Transactional
	public RespuestaCuestionarioResponse responder(Long preguntaId, RespuestaCuestionarioRequest request) {
		PreguntaCuestionario p = preguntaRepository.findById(preguntaId)
				.orElseThrow(() -> new PreguntaNoEncontradaException(preguntaId));
		faseService.registrarEdicion(p.getFaseId());
		Optional<CuestionarioRespuesta> actual = respuestaRepository.findById(preguntaId);
		if (request.respuesta() == null) {
			actual.ifPresent(respuestaRepository::delete);
			return RespuestaCuestionarioResponse.vacia(preguntaId);
		}
		if (p.getEstado() != EstadoPregunta.APROBADA) {
			throw new CampoInvalidoException("respuesta", "solo se responden las preguntas aprobadas");
		}
		CuestionarioRespuesta r = actual.orElseGet(() -> {
			CuestionarioRespuesta nueva = new CuestionarioRespuesta();
			nueva.setPreguntaId(preguntaId);
			nueva.setFaseId(p.getFaseId());
			return nueva;
		});
		r.setRespuesta(request.respuesta());
		r.setRespondidoPor(usuarioAutenticado().getId());
		r.setRespondidoEn(OffsetDateTime.now());
		respuestaRepository.saveAndFlush(r);
		return RespuestaCuestionarioResponse.desde(r, nombres(Stream.of(r.getRespondidoPor()))::get);
	}

	@Transactional
	public ObservacionCuestionarioResponse observar(Long faseId, ObservacionCuestionarioRequest request) {
		preguntaService.faseDelCuestionario(faseId, request.cicloId());
		preguntaService.validarSeccion(faseId, request.cicloId(), request.seccionId());
		faseService.registrarEdicion(faseId);
		Optional<CuestionarioObservacion> actual =
				observacionRepository.delGrupo(faseId, request.cicloId(), request.seccionId());
		// Con versión, tiene que ser la de ahora: si otro la cambió, o la borró, es un conflicto.
		if (request.version() != null
				&& !actual.map(o -> Objects.equals(request.version(), o.getActualizadoEn())).orElse(false)) {
			throw new OptimisticLockingFailureException("Las observaciones de este grupo cambiaron mientras se editaban.");
		}
		String texto = request.texto() == null ? "" : request.texto().strip();
		if (texto.isEmpty()) {
			actual.ifPresent(observacionRepository::delete);
			return ObservacionCuestionarioResponse.vacia(request.cicloId(), request.seccionId());
		}
		CuestionarioObservacion o = actual.orElseGet(() -> {
			CuestionarioObservacion nueva = new CuestionarioObservacion();
			nueva.setFaseId(faseId);
			nueva.setCicloId(request.cicloId());
			nueva.setSeccionId(request.seccionId());
			return nueva;
		});
		o.setTexto(texto);
		o.setActualizadoPor(usuarioAutenticado().getId());
		try {
			observacionRepository.saveAndFlush(o);
		} catch (DataIntegrityViolationException ex) {
			// Dos personas guardaron la primera observación del mismo grupo a la vez: la base dejó pasar una sola.
			throw new OptimisticLockingFailureException("Otra persona guardó observaciones en este grupo al mismo tiempo.");
		}
		entityManager.refresh(o);
		return ObservacionCuestionarioResponse.desde(o, nombres(Stream.of(o.getActualizadoPor()))::get);
	}

	/**
	 * El cuestionario llenado en Word: los ciclos en el orden de la 3.1 (por nombre; las preguntas sin ciclo al final),
	 * cada uno con sus grupos y su numeración (solo las preguntas aprobadas, como en la pantalla). Con {@code cicloId},
	 * solo ese ciclo.
	 */
	@Transactional(readOnly = true)
	public CuestionarioLlenadoDocx.Archivo descargar(Long faseId, Long cicloId) {
		Fase fase = preguntaService.faseDelCuestionario(faseId, cicloId);
		Proyecto proyecto = proyectoRepository.findById(fase.getProyectoId()).orElseThrow();
		List<PreguntaCuestionario> aprobadas = preguntaRepository.enOrdenConEstado(faseId, EstadoPregunta.APROBADA);
		List<CuestionarioSeccion> secciones = seccionRepository.findByFaseIdOrderByOrdenAscIdAsc(faseId);
		Map<Long, CuestionarioRespuesta> respuestas = respuestaRepository.findByFaseId(faseId).stream()
				.collect(Collectors.toMap(CuestionarioRespuesta::getPreguntaId, Function.identity()));
		List<CuestionarioObservacion> observaciones = observacionRepository.findByFaseId(faseId);

		List<CicloAuditoria> ciclos = cicloAuditoriaRepository.findByProyectoIdOrderByNombreAsc(fase.getProyectoId());
		List<CuestionarioLlenadoDocx.Bloque> bloques = new ArrayList<>();
		for (CicloAuditoria c : ciclos) {
			if (cicloId == null || cicloId.equals(c.getId())) {
				bloque(c.getId(), c.getNombre(), aprobadas, secciones, observaciones).ifPresent(bloques::add);
			}
		}
		if (cicloId == null) {
			bloque(null, null, aprobadas, secciones, observaciones).ifPresent(bloques::add);
		}
		Optional<CuestionarioRespuesta> ultima = respuestas.values().stream()
				.max(Comparator.comparing(CuestionarioRespuesta::getRespondidoEn));
		String ultimaPor = ultima.map(r -> nombres(Stream.of(r.getRespondidoPor())).get(r.getRespondidoPor())).orElse(null);
		return docx.generar(new CuestionarioLlenadoDocx.Datos(
				proyecto.getNombre(), proyecto.getRazonSocial(),
				cicloId == null ? null : ciclos.stream().filter(c -> c.getId().equals(cicloId)).findFirst()
						.map(CicloAuditoria::getNombre).orElse(null),
				bloques, respuestas, ultimaPor, ultima.map(CuestionarioRespuesta::getRespondidoEn).orElse(null)));
	}

	private Optional<CuestionarioLlenadoDocx.Bloque> bloque(
			Long cicloId, String nombre, List<PreguntaCuestionario> aprobadas, List<CuestionarioSeccion> secciones,
			List<CuestionarioObservacion> observaciones) {
		List<OrdenCuestionario.Grupo> grupos = OrdenCuestionario.armar(
				aprobadas.stream().filter(p -> Objects.equals(p.getCicloId(), cicloId)).toList(),
				secciones.stream().filter(s -> Objects.equals(s.getCicloId(), cicloId)).toList());
		if (grupos.isEmpty()) {
			return Optional.empty();
		}
		Map<Long, String> observacionDe = new java.util.HashMap<>();
		String sinSeccion = null;
		for (CuestionarioObservacion o : observaciones) {
			if (!Objects.equals(o.getCicloId(), cicloId)) {
				continue;
			}
			if (o.getSeccionId() == null) {
				sinSeccion = o.getTexto();
			} else {
				observacionDe.put(o.getSeccionId(), o.getTexto());
			}
		}
		String observacionSinSeccion = sinSeccion;
		return Optional.of(new CuestionarioLlenadoDocx.Bloque(nombre, grupos, g -> g.seccion() == null
				? observacionSinSeccion
				: observacionDe.get(g.seccion().getId())));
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
