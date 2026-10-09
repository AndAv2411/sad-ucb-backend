package bo.edu.ucb.saducb.common.audit;

import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Registro explícito en la bitácora, para lo que {@link Auditable} no puede cubrir.
 *
 * <p>El aspecto arma el detalle reflexionando sobre los parámetros del método, y eso sirve mientras
 * sean escalares (ids, un comentario). No sirve para la administración de usuarios por dos motivos,
 * y los dos son de fondo:
 *
 * <ul>
 *   <li><b>Secretos.</b> Anotar {@code UsuarioService.crear(UsuarioCreateRequest)} escribiría el
 *       {@code toString()} del request —con la contraseña en texto plano— dentro de la bitácora, que
 *       es justamente el sitio que más gente va a poder leer.
 *   <li><b>El valor anterior.</b> "Le cambiaron el rol de USUARIO a ADMINISTRADOR" solo se puede
 *       contar leyendo el rol <em>antes</em> de escribir. Un {@code @AfterReturning} llega tarde.
 * </ul>
 *
 * <p>Por eso acá se arma el detalle a mano, campo por campo, y lo que no se nombra no se guarda.
 */
@Service
public class AuditoriaService {

	private final AuditoriaLogRepository auditoriaLogRepository;
	private final UsuarioRepository usuarioRepository;

	public AuditoriaService(AuditoriaLogRepository auditoriaLogRepository, UsuarioRepository usuarioRepository) {
		this.auditoriaLogRepository = auditoriaLogRepository;
		this.usuarioRepository = usuarioRepository;
	}

	/**
	 * Registra una acción del usuario autenticado. Los pares de {@code detalle} van al JSONB tal como
	 * se los pasa: nombrar solo lo que puede leerse sin riesgo.
	 */
	@Transactional
	public void registrar(String accion, Map<String, Object> detalle) {
		auditoriaLogRepository.save(new AuditoriaLog(usuarioActual(), null, accion, aJson(detalle)));
	}

	/** Detalle de un solo par, que es el caso más común. */
	/**
	 * Para lo que pasa antes de que haya sesión —entrar con Google—, donde el contexto de seguridad todavía no tiene a
	 * nadie: el autor se indica a mano.
	 */
	public void registrarComo(Long usuarioId, String accion, Map<String, Object> detalle) {
		auditoriaLogRepository.save(new AuditoriaLog(usuarioId, null, accion, aJson(detalle)));
	}

	public void registrar(String accion, String clave, Object valor) {
		Map<String, Object> detalle = new LinkedHashMap<>();
		detalle.put(clave, valor);
		registrar(accion, detalle);
	}

	/**
	 * Lectura paginada de la bitácora, con todos los filtros opcionales.
	 *
	 * <p>Los correos se resuelven por página con una sola consulta: {@code auditoria_log.usuario_id}
	 * es una columna suelta, sin relación JPA, para que una fila sobreviva al borrado de lo que
	 * describe. Si la cuenta ya no está, el correo viaja en {@code null} y el id queda como rastro.
	 */
	@Transactional(readOnly = true)
	public Page<AuditoriaLogResponse> listar(
			Long usuarioId,
			String q,
			boolean soloAdministradores,
			String accion,
			Long proyectoId,
			OffsetDateTime desde,
			OffsetDateTime hasta,
			Pageable pageable) {
		Page<AuditoriaLog> pagina = auditoriaLogRepository.findAll(
				filtro(usuarioId, q, soloAdministradores, accion, proyectoId, desde, hasta), pageable);
		Set<Long> ids = pagina.getContent().stream()
				.map(AuditoriaLog::getUsuarioId)
				.filter(Objects::nonNull)
				.collect(Collectors.toSet());
		Map<Long, String> correos = ids.isEmpty()
				? Map.of()
				: usuarioRepository.findAllById(ids).stream()
						.collect(Collectors.toMap(Usuario::getId, Usuario::getEmail));
		return pagina.map(a -> new AuditoriaLogResponse(
				a.getId(),
				a.getUsuarioId(),
				a.getUsuarioId() == null ? null : correos.get(a.getUsuarioId()),
				a.getProyectoId(),
				a.getAccion(),
				a.getDetalle(),
				a.getCreadoEn()));
	}

	/**
	 * Criterio con los filtros que efectivamente vinieron. Un filtro ausente no agrega condición, en
	 * vez de agregar una condición que dice "o es nulo": ver el comentario de
	 * {@link AuditoriaLogRepository} sobre por qué eso falla contra Postgres.
	 */
	private Specification<AuditoriaLog> filtro(
			Long usuarioId,
			String q,
			boolean soloAdministradores,
			String accion,
			Long proyectoId,
			OffsetDateTime desde,
			OffsetDateTime hasta) {
		return (raiz, consulta, cb) -> {
			List<Predicate> condiciones = new ArrayList<>();
			if (usuarioId != null) {
				condiciones.add(cb.equal(raiz.get("usuarioId"), usuarioId));
			}
			// Los dos filtros que dependen de quién es el autor se resuelven con una subconsulta sobre
			// usuario, porque auditoria_log guarda el id suelto y no una relación: así una fila
			// sobrevive al borrado de la cuenta que describe. Una fila sin autor (usuario_id nulo)
			// queda fuera de los dos, que es lo correcto: si se filtra por persona, lo que nadie hizo
			// no corresponde.
			if (q != null && !q.isBlank()) {
				String patron = "%" + q.trim().toLowerCase() + "%";
				Subquery<Long> porTexto = consulta.subquery(Long.class);
				Root<Usuario> u = porTexto.from(Usuario.class);
				porTexto.select(u.get("id"))
						.where(cb.or(
								cb.like(cb.lower(u.get("nombre")), patron),
								cb.like(cb.lower(u.get("email")), patron)));
				condiciones.add(raiz.get("usuarioId").in(porTexto));
			}
			if (soloAdministradores) {
				Subquery<Long> admins = consulta.subquery(Long.class);
				Root<Usuario> u = admins.from(Usuario.class);
				admins.select(u.get("id")).where(cb.equal(u.get("rolSistema"), RolSistema.ADMINISTRADOR));
				condiciones.add(raiz.get("usuarioId").in(admins));
			}
			if (accion != null && !accion.isBlank()) {
				condiciones.add(cb.equal(raiz.get("accion"), accion.trim()));
			}
			if (proyectoId != null) {
				condiciones.add(cb.equal(raiz.get("proyectoId"), proyectoId));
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

	/** Las acciones que existen hoy en la tabla, para armar el filtro sin hardcodear la lista. */
	@Transactional(readOnly = true)
	public List<String> acciones() {
		return auditoriaLogRepository.accionesRegistradas();
	}

	/**
	 * Id del usuario autenticado, o {@code null} fuera de una petición con sesión. Lo expone para que
	 * quien registra pueda además nombrar al autor en un aviso, sin repetir la lectura del contexto.
	 */
	public Long usuarioAutenticadoId() {
		return usuarioActual();
	}

	private Long usuarioActual() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.getPrincipal() instanceof CustomUserDetails userDetails) {
			return userDetails.getUsuario().getId();
		}
		return null;
	}

	// JSON a mano y no Jackson: son mapas de dos o tres claves con valores escalares, y meter un
	// ObjectMapper acá haría que un error de serialización pudiera tumbar la operación que se audita.
	private String aJson(Map<String, Object> detalle) {
		StringBuilder json = new StringBuilder("{");
		boolean primero = true;
		for (Map.Entry<String, Object> par : detalle.entrySet()) {
			if (!primero) {
				json.append(',');
			}
			primero = false;
			json.append('"').append(escapar(par.getKey())).append("\":").append(valorJson(par.getValue()));
		}
		return json.append('}').toString();
	}

	private String valorJson(Object valor) {
		if (valor == null) {
			return "null";
		}
		if (valor instanceof Number || valor instanceof Boolean) {
			return valor.toString();
		}
		return "\"" + escapar(valor.toString()) + "\"";
	}

	private String escapar(String texto) {
		return escaparJson(texto);
	}

	/**
	 * Escapa un texto para ponerlo entre comillas en un JSON. También los caracteres de control: hasta el 2026-10-09 solo
	 * se escapaban la barra y las comillas, y un salto de línea —una observación de dos renglones— armaba un JSON
	 * inválido que el JSONB rechazaba, y con él la operación entera (un 500 al observar). Lo usa también
	 * {@link AuditoriaLogAspect}.
	 */
	static String escaparJson(String texto) {
		StringBuilder escapado = new StringBuilder(texto.length() + 8);
		for (int i = 0; i < texto.length(); i++) {
			char c = texto.charAt(i);
			switch (c) {
				case '\\' -> escapado.append("\\\\");
				case '"' -> escapado.append("\\\"");
				case '\n' -> escapado.append("\\n");
				case '\r' -> escapado.append("\\r");
				case '\t' -> escapado.append("\\t");
				default -> {
					if (c < 0x20) {
						escapado.append(String.format("\\u%04x", (int) c));
					} else {
						escapado.append(c);
					}
				}
			}
		}
		return escapado.toString();
	}
}
