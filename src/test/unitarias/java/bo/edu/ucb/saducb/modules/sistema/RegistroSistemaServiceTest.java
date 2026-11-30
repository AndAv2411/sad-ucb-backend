package bo.edu.ucb.saducb.modules.sistema;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import bo.edu.ucb.saducb.modules.sistema.dto.EstadoSistemaResponse;
import bo.edu.ucb.saducb.modules.sistema.entity.RegistroSistema;
import bo.edu.ucb.saducb.modules.sistema.repository.RegistroSistemaRepository;
import bo.edu.ucb.saducb.modules.sistema.service.EstadoSistemaService;
import bo.edu.ucb.saducb.modules.sistema.service.RegistroSistemaEscritor;
import bo.edu.ucb.saducb.modules.sistema.service.RegistroSistemaService;
import bo.edu.ucb.saducb.shared.ia.IaProperties;
import bo.edu.ucb.saducb.shared.ia.RagConsultaLogRepository;
import java.sql.SQLTransientConnectionException;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Pruebas unitarias (sin Spring ni base, con Mockito) de lo que una prueba de integración no puede provocar: que
 * registrar un error nunca lo empeore, aunque la base esté caída o el guardado falle, y que la IA apagada por
 * configuración se informe como apagada sin consultarla.
 */
class RegistroSistemaServiceTest {

	private final RegistroSistemaEscritor escritor = mock(RegistroSistemaEscritor.class);
	private final RegistroSistemaService servicio = new RegistroSistemaService(
			escritor, mock(RegistroSistemaRepository.class), mock(UsuarioRepository.class), 30);

	@Test
	void siNoSePuedeGuardarLaPeticionSigueSuCurso() {
		doThrow(new IllegalStateException("la tabla no existe")).when(escritor).guardar(any());
		assertThatCode(() -> servicio.registrarErrorBackend(new RuntimeException("x"), "GET", "/api/v1/x", 500))
				.doesNotThrowAnyException();
		verify(escritor).guardar(any());
	}

	@Test
	void conLaBaseCaidaNiSeIntentaGuardar() {
		servicio.registrarErrorBackend(
				new CannotGetJdbcConnectionException("sin conexión", new SQLTransientConnectionException("timeout")),
				"GET", "/api/v1/x", 500);
		servicio.registrarErrorBackend(new RuntimeException(new SQLTransientConnectionException("pool agotado")),
				"POST", "/api/v1/y", 500);
		verify(escritor, never()).guardar(any());
	}

	@Test
	void unErrorDelBackendGuardaLoNecesarioSinLaQueryString() {
		servicio.registrarErrorBackend(new IllegalStateException("se rompió"), "GET", "/api/v1/x?token=secreto", 500);
		verify(escritor).guardar(org.mockito.ArgumentMatchers.argThat(r -> r.getOrigen() == RegistroSistema.Origen.BACKEND
				&& r.getRuta().equals("GET /api/v1/x")
				&& r.getMensaje().equals("IllegalStateException: se rompió")
				&& r.getDetalle().contains("IllegalStateException")
				&& r.getEstadoHttp() == 500));
	}

	@Test
	void laIaApagadaPorConfiguracionSeInformaApagadaSinConsultarla() {
		JdbcTemplate jdbc = mock(JdbcTemplate.class);
		when(jdbc.queryForObject(anyString(), eq(String.class))).thenReturn("18.0", "66");
		RagConsultaLogRepository consultas = mock(RagConsultaLogRepository.class);
		RegistroSistemaService registros = mock(RegistroSistemaService.class);
		when(registros.contarDesde(any())).thenReturn(Map.of(RegistroSistema.Origen.BACKEND, 2L));
		@SuppressWarnings("unchecked")
		ObjectProvider<BuildProperties> build = mock(ObjectProvider.class);
		Environment entorno = mock(Environment.class);
		when(entorno.getActiveProfiles()).thenReturn(new String[0]);

		EstadoSistemaService estado = new EstadoSistemaService(jdbc,
				new IaProperties("", Duration.ofSeconds(5), Duration.ofMinutes(5), ""), consultas, registros, build, entorno, "");
		EstadoSistemaResponse r = estado.estado();

		assertThat(r.ia().estado()).isEqualTo("APAGADA");
		assertThat(r.baseDeDatos().datos()).containsEntry("Última migración", "V66");
		assertThat(r.backend().datos()).containsEntry("Versión", "(sin información de compilación)")
				.containsEntry("Perfil", "producción (sin perfil)");
		assertThat(r.errores24h()).containsEntry("BACKEND", 2L);
		assertThat(r.enlaceRegistros()).isNull();
	}

	@Test
	void conLaBaseCaidaElEstadoLoDiceYNoCuentaErrores() {
		JdbcTemplate jdbc = mock(JdbcTemplate.class);
		when(jdbc.queryForObject(anyString(), eq(String.class))).thenThrow(new CannotGetJdbcConnectionException("caída"));
		RegistroSistemaService registros = mock(RegistroSistemaService.class);
		@SuppressWarnings("unchecked")
		ObjectProvider<BuildProperties> build = mock(ObjectProvider.class);
		Environment entorno = mock(Environment.class);
		when(entorno.getActiveProfiles()).thenReturn(new String[] {"dev"});

		EstadoSistemaResponse r = new EstadoSistemaService(jdbc, new IaProperties(null, Duration.ofSeconds(5),
				Duration.ofMinutes(5), null), mock(RagConsultaLogRepository.class), registros, build, entorno,
				"https://console.cloud.google.com/logs").estado();

		assertThat(r.baseDeDatos().estado()).isEqualTo("SIN_RESPUESTA");
		assertThat(r.errores24h()).isEmpty();
		assertThat(r.enlaceRegistros()).isEqualTo("https://console.cloud.google.com/logs");
		verify(registros, never()).contarDesde(any());
	}
}
