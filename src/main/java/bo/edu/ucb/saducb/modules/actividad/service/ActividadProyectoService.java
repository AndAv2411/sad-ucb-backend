package bo.edu.ucb.saducb.modules.actividad.service;

import bo.edu.ucb.saducb.common.exception.FaseNoEncontradaException;
import bo.edu.ucb.saducb.modules.actividad.dto.ActividadProyectoResponse;
import bo.edu.ucb.saducb.modules.actividad.entity.ActividadProyecto;
import bo.edu.ucb.saducb.modules.actividad.entity.GrupoActividad;
import bo.edu.ucb.saducb.modules.actividad.entity.TipoActividad;
import bo.edu.ucb.saducb.modules.actividad.repository.ActividadProyectoRepository;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import jakarta.persistence.criteria.Predicate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * La bitácora de cada proyecto (V59): lo que pasó en el proyecto, a la vista de todo su equipo y del administrador
 * (solo lectura). Es aparte de la bitácora del sistema ({@code AuditoriaService}), que es de la seguridad y la
 * administración y solo ve el administrador. Las preguntas de la 3.1 quedan solo acá (pedido del autor).
 *
 * <p>Cada servicio registra en su operación pública, <b>en la misma transacción</b>: si la operación falla, no queda la
 * entrada. Lo de borrar se registra antes de borrar, con el nombre copiado: después ya no hay a quién preguntárselo.
 */
@Service
public class ActividadProyectoService {

	/** Lo que se copia de un texto libre: alcanza para reconocerlo en la lista. */
	public static final int MAX_EXTRACTO = 300;

	private final ActividadProyectoRepository actividadRepository;
	private final UsuarioRepository usuarioRepository;
	private final FaseRepository faseRepository;

	public ActividadProyectoService(
			ActividadProyectoRepository actividadRepository,
			UsuarioRepository usuarioRepository,
			FaseRepository faseRepository) {
		this.actividadRepository = actividadRepository;
		this.usuarioRepository = usuarioRepository;
		this.faseRepository = faseRepository;
	}

	/**
	 * Registra algo que hizo quien está autenticado. {@code pares}: clave, valor, clave, valor… Los valores {@code null}
	 * no se guardan y los textos se recortan a {@link #MAX_EXTRACTO}.
	 */
	@Transactional
	public void registrar(Long proyectoId, Long faseId, TipoActividad tipo, Object... pares) {
		actividadRepository.save(new ActividadProyecto(proyectoId, faseId, usuarioAutenticado(), tipo, detalle(pares)));
	}

	/** Lo mismo, en una sub-fase: el proyecto sale de ella. */
	@Transactional
	public void registrar(Fase fase, TipoActividad tipo, Object... pares) {
		registrar(fase.getProyectoId(), fase.getId(), tipo, pares);
	}

	/** Lo mismo, cuando solo se tiene el id de la sub-fase. */
	@Transactional
	public void registrarEnFase(Long faseId, TipoActividad tipo, Object... pares) {
		registrar(faseRepository.findById(faseId).orElseThrow(() -> new FaseNoEncontradaException(faseId)), tipo, pares);
	}

	@Transactional(readOnly = true)
	public Page<ActividadProyectoResponse> listar(
			Long proyectoId,
			Long faseId,
			Long usuarioId,
			GrupoActividad grupo,
			OffsetDateTime desde,
			OffsetDateTime hasta,
			Pageable pageable) {
		Page<ActividadProyecto> pagina =
				actividadRepository.findAll(filtro(proyectoId, faseId, usuarioId, grupo, desde, hasta), pageable);
		Map<Long, String> nombres = porId(
				usuarioRepository::findAllById,
				pagina.getContent().stream().map(ActividadProyecto::getUsuarioId),
				Usuario::getId,
				Usuario::getNombre);
		Map<Long, Fase> fases = porId(
				faseRepository::findAllById,
				pagina.getContent().stream().map(ActividadProyecto::getFaseId),
				Fase::getId,
				Function.identity());
		return pagina.map(a -> {
			Fase fase = a.getFaseId() == null ? null : fases.get(a.getFaseId());
			return new ActividadProyectoResponse(
					a.getId(),
					a.getTipo(),
					a.getTipo().getGrupo(),
					a.getFaseId(),
					fase == null ? null : fase.getCodigo(),
					fase == null ? null : fase.getNombre(),
					a.getUsuarioId(),
					a.getUsuarioId() == null ? null : nombres.get(a.getUsuarioId()),
					a.getDetalle(),
					a.isReconstruida(),
					a.getCreadoEn());
		});
	}

	/** Un filtro ausente no agrega condición (como en la bitácora del sistema). */
	private static Specification<ActividadProyecto> filtro(
			Long proyectoId, Long faseId, Long usuarioId, GrupoActividad grupo, OffsetDateTime desde, OffsetDateTime hasta) {
		return (raiz, consulta, cb) -> {
			List<Predicate> condiciones = new ArrayList<>();
			condiciones.add(cb.equal(raiz.get("proyectoId"), proyectoId));
			if (faseId != null) {
				condiciones.add(cb.equal(raiz.get("faseId"), faseId));
			}
			if (usuarioId != null) {
				condiciones.add(cb.equal(raiz.get("usuarioId"), usuarioId));
			}
			if (grupo != null) {
				condiciones.add(raiz.get("tipo").in(TipoActividad.delGrupo(grupo)));
			}
			if (desde != null) {
				condiciones.add(cb.greaterThanOrEqualTo(raiz.get("creadoEn"), desde));
			}
			if (hasta != null) {
				condiciones.add(cb.lessThanOrEqualTo(raiz.get("creadoEn"), hasta));
			}
			return cb.and(condiciones.toArray(new Predicate[0]));
		};
	}

	/** Recorta un texto libre para el detalle; {@code null} sigue siendo {@code null}. */
	public static String extracto(String texto) {
		if (texto == null) {
			return null;
		}
		String limpio = texto.strip();
		return limpio.length() <= MAX_EXTRACTO ? limpio : limpio.substring(0, MAX_EXTRACTO - 1).stripTrailing() + "…";
	}

	private static Map<String, Object> detalle(Object... pares) {
		if (pares.length % 2 != 0) {
			throw new IllegalArgumentException("El detalle va en pares clave, valor");
		}
		Map<String, Object> detalle = new LinkedHashMap<>();
		for (int i = 0; i < pares.length; i += 2) {
			Object valor = pares[i + 1];
			if (valor != null) {
				detalle.put((String) pares[i], valor instanceof String s ? extracto(s) : valor);
			}
		}
		return detalle;
	}

	private static <E, V> Map<Long, V> porId(
			Function<List<Long>, List<E>> buscar,
			Stream<Long> ids,
			Function<E, Long> id,
			Function<E, V> valor) {
		List<Long> distintos = ids.filter(Objects::nonNull).distinct().toList();
		if (distintos.isEmpty()) {
			return Map.of();
		}
		return buscar.apply(distintos).stream().collect(Collectors.toMap(id, valor));
	}

	private static Long usuarioAutenticado() {
		Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
		if (autenticacion != null && autenticacion.getPrincipal() instanceof CustomUserDetails usuario) {
			return usuario.getUsuario().getId();
		}
		return null;
	}
}
