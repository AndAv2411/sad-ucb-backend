package bo.edu.ucb.saducb.modules.sistema.service;

import bo.edu.ucb.saducb.modules.sistema.dto.EstadoSistemaResponse;
import bo.edu.ucb.saducb.modules.sistema.dto.EstadoSistemaResponse.Servicio;
import bo.edu.ucb.saducb.shared.ia.IaProperties;
import bo.edu.ucb.saducb.shared.ia.RagConsultaLogRepository;
import java.lang.management.ManagementFactory;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.info.BuildProperties;
import org.springframework.core.env.Environment;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * La foto de «Estado del sistema» (V66) para la persona de IT: cómo están el backend, la base y la IA, cuántos errores
 * hubo en las últimas 24 horas y dónde ver el detalle completo.
 *
 * <p>La IA se consulta en su {@code /health} con un tope de 3 segundos, aparte del cliente de las sugerencias (que
 * espera minutos). Esa consulta <b>no</b> se registra como error si falla: la pantalla se refresca sola cada pocos
 * segundos y llenaría el registro con la misma falla. Lo que se ve acá es el estado del momento.
 */
@Service
public class EstadoSistemaService {

	private static final Duration TOPE_SALUD_IA = Duration.ofSeconds(3);

	private final JdbcTemplate jdbc;
	private final IaProperties ia;
	private final RagConsultaLogRepository consultasIa;
	private final RegistroSistemaService registros;
	private final ObjectProvider<BuildProperties> build;
	private final Environment entorno;
	private final String enlaceRegistros;
	private final RestClient clienteSalud;

	public EstadoSistemaService(
			JdbcTemplate jdbc,
			IaProperties ia,
			RagConsultaLogRepository consultasIa,
			RegistroSistemaService registros,
			ObjectProvider<BuildProperties> build,
			Environment entorno,
			@Value("${sad-ucb.sistema.enlace-registros:}") String enlaceRegistros) {
		this.jdbc = jdbc;
		this.ia = ia;
		this.consultasIa = consultasIa;
		this.registros = registros;
		this.build = build;
		this.entorno = entorno;
		this.enlaceRegistros = enlaceRegistros == null || enlaceRegistros.isBlank() ? null : enlaceRegistros.strip();
		SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
		fabrica.setConnectTimeout(TOPE_SALUD_IA);
		fabrica.setReadTimeout(TOPE_SALUD_IA);
		this.clienteSalud = RestClient.builder().requestFactory(fabrica).build();
	}

	public EstadoSistemaResponse estado() {
		OffsetDateTime ahora = OffsetDateTime.now();
		Map<String, Long> errores = new LinkedHashMap<>();
		Long consultas = null;
		Servicio base = baseDeDatos();
		if ("FUNCIONANDO".equals(base.estado())) {
			registros.contarDesde(ahora.minusHours(24)).forEach((origen, n) -> errores.put(origen.name(), n));
			consultas = consultasIa.countByCreadoEnGreaterThanEqual(ahora.minusHours(24));
		}
		return new EstadoSistemaResponse(ahora, backend(), base, ia(), errores, consultas, enlaceRegistros);
	}

	private Servicio backend() {
		Map<String, String> datos = new LinkedHashMap<>();
		BuildProperties b = build.getIfAvailable();
		datos.put("Versión", b != null ? b.getVersion() : "(sin información de compilación)");
		if (b != null && b.getTime() != null) {
			datos.put("Compilado", b.getTime().atOffset(ZoneOffset.UTC).toString());
		}
		Instant inicio = Instant.ofEpochMilli(ManagementFactory.getRuntimeMXBean().getStartTime());
		datos.put("En marcha desde", inicio.atOffset(ZoneOffset.UTC).toString());
		datos.put("Java", System.getProperty("java.version"));
		String[] perfiles = entorno.getActiveProfiles();
		datos.put("Perfil", perfiles.length == 0 ? "producción (sin perfil)" : String.join(", ", perfiles));
		return new Servicio("FUNCIONANDO", "Responde: es el que está contestando esta consulta.", null, datos);
	}

	private Servicio baseDeDatos() {
		long t0 = System.nanoTime();
		try {
			String version = jdbc.queryForObject("SELECT current_setting('server_version')", String.class);
			long latencia = (System.nanoTime() - t0) / 1_000_000;
			Map<String, String> datos = new LinkedHashMap<>();
			datos.put("PostgreSQL", version);
			String migracion = jdbc.queryForObject(
					"SELECT version FROM flyway_schema_history WHERE success ORDER BY installed_rank DESC LIMIT 1",
					String.class);
			datos.put("Última migración", migracion == null ? "—" : "V" + migracion);
			return new Servicio("FUNCIONANDO", "Responde.", latencia, datos);
		} catch (RuntimeException ex) {
			return new Servicio("SIN_RESPUESTA", "No responde: " + ex.getClass().getSimpleName() + ".", null, Map.of());
		}
	}

	private Servicio ia() {
		if (!ia.configurada()) {
			return new Servicio("APAGADA", "Desactivada en la configuración (sad-ucb.ia.url vacía): sus botones responden "
					+ "«IA no disponible» y el resto del sistema funciona igual.", null, Map.of());
		}
		Map<String, String> datos = new LinkedHashMap<>();
		datos.put("Dirección", URI.create(ia.url()).getHost());
		// /health no lo pide, así que «Responde» no prueba el token: se informa si está puesto (2026-11-30).
		datos.put("Token", ia.conToken() ? "Configurado" : "Sin token (solo en local)");
		long t0 = System.nanoTime();
		try {
			clienteSalud.get().uri(ia.url().replaceAll("/+$", "") + "/health").retrieve().toBodilessEntity();
			return new Servicio("FUNCIONANDO", "Responde.", (System.nanoTime() - t0) / 1_000_000, datos);
		} catch (RestClientResponseException ex) {
			return new Servicio("SIN_RESPUESTA", "Respondió con error " + ex.getStatusCode().value() + ".", null, datos);
		} catch (RestClientException | IllegalArgumentException ex) {
			return new Servicio("SIN_RESPUESTA",
					"No respondió en " + TOPE_SALUD_IA.toSeconds() + " segundos o rechazó la conexión.", null, datos);
		}
	}
}
