package bo.edu.ucb.saducb.modules.sistema.service;

import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import bo.edu.ucb.saducb.modules.sistema.dto.ErrorClienteRequest;
import bo.edu.ucb.saducb.modules.sistema.dto.RegistroSistemaResponse;
import bo.edu.ucb.saducb.modules.sistema.entity.RegistroSistema;
import bo.edu.ucb.saducb.modules.sistema.repository.RegistroSistemaRepository;
import bo.edu.ucb.saducb.modules.sistema.web.ReferenciaFiltro;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import jakarta.persistence.criteria.Predicate;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Los errores técnicos recientes para «Estado del sistema» (V66, pedido del panelista del 2026-10-16).
 *
 * <ul>
 *   <li><b>Backend:</b> lo que llega como 500 al manejador global. Los 4xx no: son errores del pedido, no fallas, y con
 *       la dirección pública cualquier bot los generaría por miles.
 *   <li><b>IA:</b> las fallas del servicio de IA, con su causa técnica. Si la IA está apagada por configuración no se
 *       registra nada: no es una falla.
 *   <li><b>Frontend:</b> los errores del navegador que reporta el frontend, con un tope por usuario.
 * </ul>
 *
 * <p><b>Registrar nunca empeora el error:</b> todo va en un try/catch que solo deja una línea en el log, y si la falla
 * es la conexión a la base ni se intenta guardar (esperaría el tope del pool y el usuario con él). Nunca se guardan
 * cuerpos de peticiones, contraseñas, tokens ni la query string de una ruta. Se purga solo pasado
 * {@code sad-ucb.sistema.retencion-dias}.
 */
@Service
public class RegistroSistemaService {

	private static final Logger log = LoggerFactory.getLogger(RegistroSistemaService.class);

	static final int MAX_MENSAJE = 1000;
	static final int MAX_DETALLE = 8000;
	static final int MAX_RUTA = 500;
	static final int MAX_NAVEGADOR = 300;
	/** Tope de reportes del navegador por usuario y ventana: un error en un bucle no llena la tabla. */
	static final int MAX_REPORTES_CLIENTE = 30;
	static final Duration VENTANA_REPORTES = Duration.ofMinutes(10);

	private final RegistroSistemaEscritor escritor;
	private final RegistroSistemaRepository repository;
	private final UsuarioRepository usuarioRepository;
	private final int retencionDias;
	private final Map<Long, Deque<Instant>> reportesPorUsuario = new ConcurrentHashMap<>();

	public RegistroSistemaService(
			RegistroSistemaEscritor escritor,
			RegistroSistemaRepository repository,
			UsuarioRepository usuarioRepository,
			@Value("${sad-ucb.sistema.retencion-dias:30}") int retencionDias) {
		this.escritor = escritor;
		this.repository = repository;
		this.usuarioRepository = usuarioRepository;
		this.retencionDias = retencionDias;
	}

	/** Un 500 del backend. */
	public void registrarErrorBackend(Throwable ex, String metodo, String uri, int estadoHttp) {
		if (esFallaDeConexionABase(ex)) {
			log.warn("[ref {}] No se registra el error en registro_sistema: la falla es la conexión a la base",
					ReferenciaFiltro.actual());
			return;
		}
		RegistroSistema r = nuevo(RegistroSistema.Origen.BACKEND, RegistroSistema.Nivel.ERROR);
		r.setMensaje(recortar(ex.getClass().getSimpleName() + ": " + Objects.toString(ex.getMessage(), "(sin mensaje)"),
				MAX_MENSAJE));
		r.setDetalle(recortar(traza(ex), MAX_DETALLE));
		r.setRuta(recortar(metodo + " " + sinQuery(uri), MAX_RUTA));
		r.setEstadoHttp((short) estadoHttp);
		guardar(r);
	}

	/** Una falla del servicio de IA, con la causa que dejó el cliente HTTP. */
	public void registrarFallaIa(String causaTecnica, String metodo, String uri) {
		RegistroSistema r = nuevo(RegistroSistema.Origen.IA, RegistroSistema.Nivel.ERROR);
		r.setMensaje("El servicio de IA no respondió como se esperaba");
		r.setDetalle(recortar(causaTecnica, MAX_DETALLE));
		r.setRuta(recortar(metodo + " " + sinQuery(uri), MAX_RUTA));
		r.setEstadoHttp((short) 503);
		guardar(r);
	}

	/** Un error del navegador. false si se descartó por el tope del usuario. */
	public boolean registrarErrorCliente(ErrorClienteRequest pedido, String navegador) {
		Long usuarioId = usuarioActual();
		if (usuarioId != null && !dentroDelTope(usuarioId)) {
			return false;
		}
		RegistroSistema r = nuevo(RegistroSistema.Origen.FRONTEND, RegistroSistema.Nivel.ERROR);
		r.setMensaje(recortar(pedido.mensaje().strip(), MAX_MENSAJE));
		r.setDetalle(recortar(pedido.detalle(), MAX_DETALLE));
		r.setRuta(recortar(sinQuery(pedido.ruta()), MAX_RUTA));
		r.setNavegador(recortar(navegador, MAX_NAVEGADOR));
		guardar(r);
		return true;
	}

	/** Filtros opcionales: origen, nivel, texto (mensaje, ruta o referencia) y rango de fechas. Lo más nuevo primero. */
	@Transactional(readOnly = true)
	public Page<RegistroSistemaResponse> listar(
			RegistroSistema.Origen origen,
			RegistroSistema.Nivel nivel,
			String q,
			OffsetDateTime desde,
			OffsetDateTime hasta,
			Pageable pageable) {
		Page<RegistroSistema> pagina = repository.findAll(filtro(origen, nivel, q, desde, hasta), pageable);
		List<Long> ids = pagina.getContent().stream().map(RegistroSistema::getUsuarioId).filter(Objects::nonNull)
				.distinct().toList();
		Map<Long, String> nombres = ids.isEmpty()
				? Map.of()
				: usuarioRepository.findAllById(ids).stream().collect(Collectors.toMap(Usuario::getId, Usuario::getNombre));
		return pagina.map(r -> RegistroSistemaResponse.desde(r, r.getUsuarioId() == null ? null : nombres.get(r.getUsuarioId())));
	}

	@Transactional(readOnly = true)
	public Map<RegistroSistema.Origen, Long> contarDesde(OffsetDateTime desde) {
		Map<RegistroSistema.Origen, Long> cuenta = new EnumMap<>(RegistroSistema.Origen.class);
		for (RegistroSistema.Origen o : RegistroSistema.Origen.values()) {
			cuenta.put(o, 0L);
		}
		for (Object[] fila : repository.contarPorOrigenDesde(desde)) {
			cuenta.put((RegistroSistema.Origen) fila[0], ((Number) fila[1]).longValue());
		}
		return cuenta;
	}

	/** Borra lo que pasó la retención. De madrugada, como la purga de tokens. */
	@Scheduled(cron = "${sad-ucb.sistema.purga-cron:0 45 3 * * *}")
	@Transactional
	public int purgar() {
		int borrados = repository.borrarAnterioresA(OffsetDateTime.now().minusDays(retencionDias));
		if (borrados > 0) {
			log.info("Purga de registro_sistema: {} registros de más de {} días", borrados, retencionDias);
		}
		return borrados;
	}

	// --- Ayudantes -----------------------------------------------------------------------------------------------------

	private RegistroSistema nuevo(RegistroSistema.Origen origen, RegistroSistema.Nivel nivel) {
		RegistroSistema r = new RegistroSistema();
		r.setOrigen(origen);
		r.setNivel(nivel);
		r.setReferencia(ReferenciaFiltro.actual());
		r.setUsuarioId(usuarioActual());
		return r;
	}

	/** Nunca lanza: si no se puede guardar, queda una línea en el log y la petición sigue su curso. */
	private void guardar(RegistroSistema r) {
		try {
			escritor.guardar(r);
		} catch (RuntimeException ex) {
			log.warn("[ref {}] No se pudo guardar en registro_sistema: {}", r.getReferencia(), ex.getMessage());
		}
	}

	private boolean dentroDelTope(Long usuarioId) {
		Instant ahora = Instant.now();
		Deque<Instant> recientes = reportesPorUsuario.computeIfAbsent(usuarioId, k -> new ArrayDeque<>());
		synchronized (recientes) {
			while (!recientes.isEmpty() && recientes.peekFirst().isBefore(ahora.minus(VENTANA_REPORTES))) {
				recientes.pollFirst();
			}
			if (recientes.size() >= MAX_REPORTES_CLIENTE) {
				return false;
			}
			recientes.addLast(ahora);
			return true;
		}
	}

	static boolean esFallaDeConexionABase(Throwable ex) {
		for (Throwable t = ex; t != null; t = t.getCause() == t ? null : t.getCause()) {
			if (t instanceof CannotGetJdbcConnectionException
					|| t instanceof DataAccessResourceFailureException
					|| t instanceof SQLTransientConnectionException
					|| (t instanceof SQLException sql && sql.getSQLState() != null && sql.getSQLState().startsWith("08"))) {
				return true;
			}
		}
		return false;
	}

	/** La traza con sus causas, 25 líneas por excepción: lo que hace falta para ubicar el problema. */
	static String traza(Throwable ex) {
		StringBuilder sb = new StringBuilder();
		int niveles = 0;
		for (Throwable t = ex; t != null && niveles < 5; t = t.getCause() == t ? null : t.getCause(), niveles++) {
			if (niveles > 0) {
				sb.append("Causado por: ");
			}
			sb.append(t.getClass().getName()).append(": ").append(Objects.toString(t.getMessage(), "")).append('\n');
			StackTraceElement[] pila = t.getStackTrace();
			for (int i = 0; i < Math.min(25, pila.length); i++) {
				sb.append("\tat ").append(pila[i]).append('\n');
			}
		}
		return sb.toString();
	}

	static String sinQuery(String ruta) {
		if (ruta == null) {
			return null;
		}
		int corte = ruta.length();
		for (char c : new char[] {'?', '#'}) {
			int i = ruta.indexOf(c);
			if (i >= 0) {
				corte = Math.min(corte, i);
			}
		}
		return ruta.substring(0, corte);
	}

	static String recortar(String texto, int maximo) {
		if (texto == null) {
			return null;
		}
		return texto.length() <= maximo ? texto : texto.substring(0, maximo - 1) + "…";
	}

	private static Long usuarioActual() {
		Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
		return autenticacion != null && autenticacion.getPrincipal() instanceof CustomUserDetails u
				? u.getUsuario().getId()
				: null;
	}

	private static Specification<RegistroSistema> filtro(
			RegistroSistema.Origen origen,
			RegistroSistema.Nivel nivel,
			String q,
			OffsetDateTime desde,
			OffsetDateTime hasta) {
		return (raiz, consulta, cb) -> {
			List<Predicate> condiciones = new ArrayList<>();
			if (origen != null) {
				condiciones.add(cb.equal(raiz.get("origen"), origen));
			}
			if (nivel != null) {
				condiciones.add(cb.equal(raiz.get("nivel"), nivel));
			}
			if (q != null && !q.isBlank()) {
				String patron = "%" + q.strip().toLowerCase(Locale.ROOT) + "%";
				condiciones.add(cb.or(
						cb.equal(raiz.get("referencia"), q.strip().toUpperCase(Locale.ROOT)),
						cb.like(cb.lower(raiz.get("mensaje")), patron),
						cb.like(cb.lower(raiz.get("ruta")), patron)));
			}
			if (desde != null) {
				condiciones.add(cb.greaterThanOrEqualTo(raiz.get("creadoEn"), desde));
			}
			if (hasta != null) {
				condiciones.add(cb.lessThan(raiz.get("creadoEn"), hasta));
			}
			return cb.and(condiciones.toArray(Predicate[]::new));
		};
	}
}
