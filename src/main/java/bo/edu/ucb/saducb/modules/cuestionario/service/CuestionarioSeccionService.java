package bo.edu.ucb.saducb.modules.cuestionario.service;

import bo.edu.ucb.saducb.common.NombreComparable;
import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.common.exception.OrdenDesactualizadoException;
import bo.edu.ucb.saducb.common.exception.SeccionNoEncontradaException;
import bo.edu.ucb.saducb.modules.actividad.entity.TipoActividad;
import bo.edu.ucb.saducb.modules.actividad.service.ActividadProyectoService;
import bo.edu.ucb.saducb.modules.ciclo.repository.CicloAuditoriaRepository;
import bo.edu.ucb.saducb.modules.cuestionario.dto.OrdenCuestionarioRequest;
import bo.edu.ucb.saducb.modules.cuestionario.dto.SeccionCuestionarioRequest;
import bo.edu.ucb.saducb.modules.cuestionario.dto.SeccionCuestionarioResponse;
import bo.edu.ucb.saducb.modules.cuestionario.entity.CuestionarioSeccion;
import bo.edu.ucb.saducb.modules.cuestionario.entity.PreguntaCuestionario;
import bo.edu.ucb.saducb.modules.cuestionario.repository.CuestionarioSeccionRepository;
import bo.edu.ucb.saducb.modules.cuestionario.repository.PreguntaCuestionarioRepository;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Las secciones del cuestionario de la 3.1 y el orden de sus preguntas (V61, pedidos P3 y P4 de la presentación del
 * 2026-10-13).
 *
 * <ul>
 *   <li>Una sección es de un ciclo (o de las preguntas sin ciclo) y agrupa preguntas. Crearla, renombrarla, borrarla y
 *       reordenar es contenido de la sub-fase: cualquier miembro, y nada con la 3.1 revisada o aprobada
 *       ({@code registrarEdicion}).
 *   <li>El nombre no se repite dentro del ciclo, sin mirar mayúsculas, tildes ni espacios, como los ciclos.
 *   <li>Borrar una sección deja sus preguntas sin sección, con su revisión.
 *   <li><b>Reordenar no es editar</b>: no cambia el estado de las preguntas ni su versión, así que nadie que tuviera una
 *       abierta para editar o revisar se lleva un «Conflicto de edición».
 * </ul>
 */
@Service
public class CuestionarioSeccionService {

	private final CuestionarioSeccionRepository seccionRepository;
	private final PreguntaCuestionarioRepository preguntaRepository;
	private final PreguntaCuestionarioService preguntaService;
	private final CicloAuditoriaRepository cicloAuditoriaRepository;
	private final FaseService faseService;
	private final ActividadProyectoService actividadService;

	@PersistenceContext
	private EntityManager entityManager;

	public CuestionarioSeccionService(
			CuestionarioSeccionRepository seccionRepository,
			PreguntaCuestionarioRepository preguntaRepository,
			PreguntaCuestionarioService preguntaService,
			CicloAuditoriaRepository cicloAuditoriaRepository,
			FaseService faseService,
			ActividadProyectoService actividadService) {
		this.seccionRepository = seccionRepository;
		this.preguntaRepository = preguntaRepository;
		this.preguntaService = preguntaService;
		this.cicloAuditoriaRepository = cicloAuditoriaRepository;
		this.faseService = faseService;
		this.actividadService = actividadService;
	}

	@Transactional(readOnly = true)
	public List<SeccionCuestionarioResponse> listar(Long faseId) {
		preguntaService.faseDelCuestionario(faseId, null);
		return seccionRepository.findByFaseIdOrderByOrdenAscIdAsc(faseId).stream()
				.map(SeccionCuestionarioResponse::desde)
				.toList();
	}

	@Transactional
	public SeccionCuestionarioResponse crear(Long faseId, SeccionCuestionarioRequest request) {
		Fase fase = preguntaService.faseDelCuestionario(faseId, request.cicloId());
		faseService.registrarEdicion(faseId);
		String nombre = NombreComparable.limpio(request.nombre());
		validarNombreLibre(faseId, request.cicloId(), nombre, null);
		CuestionarioSeccion s = new CuestionarioSeccion();
		s.setFaseId(faseId);
		s.setCicloId(request.cicloId());
		s.setNombre(nombre);
		s.setOrden(seccionRepository.maximoOrden(faseId, request.cicloId()) + 1);
		s.setCreadoPor(usuarioAutenticado());
		SeccionCuestionarioResponse respuesta = guardar(s);
		actividadService.registrar(fase, TipoActividad.SECCION_CREADA, "nombre", nombre, "ciclo", nombreCiclo(s.getCicloId()));
		return respuesta;
	}

	@Transactional
	public SeccionCuestionarioResponse renombrar(Long seccionId, SeccionCuestionarioRequest request) {
		CuestionarioSeccion s = obtener(seccionId);
		faseService.registrarEdicion(s.getFaseId());
		if (request.version() != null && !Objects.equals(request.version(), s.getActualizadoEn())) {
			throw new OptimisticLockingFailureException("La versión enviada para la sección " + seccionId + " no coincide.");
		}
		String nombre = NombreComparable.limpio(request.nombre());
		if (nombre.equals(s.getNombre())) {
			return SeccionCuestionarioResponse.desde(s);
		}
		validarNombreLibre(s.getFaseId(), s.getCicloId(), nombre, s.getId());
		String antes = s.getNombre();
		s.setNombre(nombre);
		SeccionCuestionarioResponse respuesta = guardar(s);
		actividadService.registrarEnFase(s.getFaseId(), TipoActividad.SECCION_RENOMBRADA,
				"de", antes, "a", nombre, "ciclo", nombreCiclo(s.getCicloId()));
		return respuesta;
	}

	/** Sus preguntas quedan sin sección (la base lo hace sola: {@code ON DELETE SET NULL}), con su revisión. */
	@Transactional
	public void eliminar(Long seccionId) {
		CuestionarioSeccion s = obtener(seccionId);
		faseService.registrarEdicion(s.getFaseId());
		long preguntas = preguntaRepository.countBySeccionId(seccionId);
		actividadService.registrarEnFase(s.getFaseId(), TipoActividad.SECCION_BORRADA,
				"nombre", s.getNombre(), "ciclo", nombreCiclo(s.getCicloId()), "preguntas", preguntas > 0 ? preguntas : null);
		seccionRepository.delete(s);
		seccionRepository.flush();
		// Las preguntas ya cargadas en esta transacción no se enteran del SET NULL de la base.
		entityManager.clear();
	}

	/**
	 * El orden completo de un ciclo: las secciones en orden y todas las preguntas en orden, cada una con su sección. Tiene
	 * que ser exactamente lo que el ciclo tiene ahora (409 «Orden desactualizado» si no). Se escribe sin tocar las
	 * versiones ni el estado de las preguntas.
	 */
	@Transactional
	public void ordenar(Long faseId, OrdenCuestionarioRequest request) {
		preguntaService.faseDelCuestionario(faseId, request.cicloId());
		faseService.registrarEdicion(faseId);
		Long cicloId = request.cicloId();

		Set<Long> secciones = new HashSet<>();
		seccionRepository.findByFaseIdOrderByOrdenAscIdAsc(faseId).stream()
				.filter(s -> Objects.equals(s.getCicloId(), cicloId))
				.forEach(s -> secciones.add(s.getId()));
		Set<Long> preguntas = new HashSet<>();
		preguntaRepository.enOrden(faseId).stream()
				.filter(p -> Objects.equals(p.getCicloId(), cicloId))
				.map(PreguntaCuestionario::getId)
				.forEach(preguntas::add);

		boolean mismasSecciones = request.secciones().size() == secciones.size()
				&& new HashSet<>(request.secciones()).equals(secciones);
		List<Long> idsPedidos = request.preguntas().stream().map(OrdenCuestionarioRequest.Item::id).toList();
		boolean mismasPreguntas = idsPedidos.size() == preguntas.size() && new HashSet<>(idsPedidos).equals(preguntas);
		boolean seccionesValidas = request.preguntas().stream()
				.allMatch(i -> i.seccionId() == null || secciones.contains(i.seccionId()));
		if (!mismasSecciones || !mismasPreguntas || !seccionesValidas) {
			throw new OrdenDesactualizadoException();
		}

		for (int i = 0; i < request.secciones().size(); i++) {
			seccionRepository.moverA(request.secciones().get(i), i + 1);
		}
		for (int i = 0; i < request.preguntas().size(); i++) {
			OrdenCuestionarioRequest.Item item = request.preguntas().get(i);
			preguntaRepository.moverA(item.id(), i + 1, item.seccionId());
		}
		entityManager.clear();
	}

	/** Sin otra sección del mismo ciclo con ese nombre, sin mirar mayúsculas, tildes ni espacios (como los ciclos). */
	private void validarNombreLibre(Long faseId, Long cicloId, String nombre, Long excepto) {
		String buscado = NombreComparable.de(nombre);
		for (CuestionarioSeccion otra : seccionRepository.findByFaseIdOrderByOrdenAscIdAsc(faseId)) {
			if (Objects.equals(otra.getCicloId(), cicloId) && !otra.getId().equals(excepto)
					&& NombreComparable.de(otra.getNombre()).equals(buscado)) {
				throw new CampoInvalidoException("nombre", "ya hay una sección «" + otra.getNombre() + "» en este ciclo");
			}
		}
	}

	/** Guarda y relee: la versión devuelta tiene que ser la que el próximo renombrado va a comparar. */
	private SeccionCuestionarioResponse guardar(CuestionarioSeccion s) {
		seccionRepository.saveAndFlush(s);
		entityManager.refresh(s);
		return SeccionCuestionarioResponse.desde(s);
	}

	private String nombreCiclo(Long cicloId) {
		return cicloId == null ? null : cicloAuditoriaRepository.findById(cicloId).map(c -> c.getNombre()).orElse(null);
	}

	private CuestionarioSeccion obtener(Long id) {
		return seccionRepository.findById(id).orElseThrow(() -> new SeccionNoEncontradaException(id));
	}

	private static Long usuarioAutenticado() {
		Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
		if (autenticacion != null && autenticacion.getPrincipal() instanceof CustomUserDetails usuario) {
			return usuario.getUsuario().getId();
		}
		throw new AccessDeniedException("Sin sesión");
	}
}
