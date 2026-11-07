package bo.edu.ucb.saducb.modules.hallazgo.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.common.exception.HallazgoRechazadoException;
import bo.edu.ucb.saducb.modules.actividad.service.ActividadProyectoService;
import bo.edu.ucb.saducb.modules.hallazgo.dto.HallazgoRequest;
import bo.edu.ucb.saducb.modules.hallazgo.dto.RevisarHallazgoRequest;
import bo.edu.ucb.saducb.modules.hallazgo.entity.EstadoHallazgo;
import bo.edu.ucb.saducb.modules.hallazgo.entity.Hallazgo;
import bo.edu.ucb.saducb.modules.hallazgo.entity.ImpactoHallazgo;
import bo.edu.ucb.saducb.modules.hallazgo.repository.HallazgoRepository;
import bo.edu.ucb.saducb.modules.notificacion.service.NotificacionService;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import jakarta.persistence.EntityManager;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Pruebas unitarias de la revisión de los hallazgos (V64, P5), con los repositorios simulados: aceptar y rechazar con
 * motivo, que el rechazado quede como registro (no se edita ni se borra), que editar uno aceptado lo vuelva a pendiente
 * y que una versión vieja no pise lo que guardó otro.
 */
class HallazgoServiceTest {

	private static final long HALLAZGO = 5L;
	private static final long AUTORA = 3L;
	private static final long REVISORA = 2L;
	private static final OffsetDateTime VERSION = OffsetDateTime.parse("2026-10-16T10:00:00Z");

	private final HallazgoRepository repositorio = mock(HallazgoRepository.class);
	private final ActividadProyectoService actividad = mock(ActividadProyectoService.class);
	private final NotificacionService notificaciones = mock(NotificacionService.class);
	private final HallazgoService servicio = new HallazgoService(
			repositorio, actividad, notificaciones, mock(UsuarioRepository.class), mock(HallazgoArchivoService.class));
	private Hallazgo hallazgo;

	@BeforeEach
	void escenario() {
		ReflectionTestUtils.setField(servicio, "entityManager", mock(EntityManager.class));
		hallazgo = new Hallazgo();
		hallazgo.setId(HALLAZGO);
		hallazgo.setProyectoId(1L);
		hallazgo.setCreadoPor(AUTORA);
		hallazgo.setCondicion("Las conciliaciones no tienen firma.");
		hallazgo.setEstado(EstadoHallazgo.PENDIENTE);
		ReflectionTestUtils.setField(hallazgo, "actualizadoEn", VERSION);
		when(repositorio.findById(HALLAZGO)).thenReturn(Optional.of(hallazgo));
		sesionDe(REVISORA, "Paola Guzmán");
	}

	@AfterEach
	void sinSesion() {
		SecurityContextHolder.clearContext();
	}

	private static void sesionDe(long id, String nombre) {
		Usuario u = new Usuario();
		u.setId(id);
		u.setNombre(nombre);
		CustomUserDetails detalles = new CustomUserDetails(u);
		SecurityContextHolder.getContext().setAuthentication(
				new UsernamePasswordAuthenticationToken(detalles, null, detalles.getAuthorities()));
	}

	private HallazgoRequest edicion(String condicion) {
		return new HallazgoRequest(condicion, null, null, null, null, null, null, VERSION);
	}

	@Test
	void aceptarDejaLaFirmaDeQuienRevisa() {
		servicio.aceptar(HALLAZGO, new RevisarHallazgoRequest(null, VERSION));
		assertThat(hallazgo.getEstado()).isEqualTo(EstadoHallazgo.ACEPTADO);
		assertThat(hallazgo.getRevisadoPor()).isEqualTo(REVISORA);
		assertThat(hallazgo.getRevisadoEn()).isNotNull();
	}

	@Test
	void rechazarExigeMotivo() {
		for (String motivo : new String[] {null, "", "   "}) {
			assertThatThrownBy(() -> servicio.rechazar(HALLAZGO, new RevisarHallazgoRequest(motivo, VERSION)))
					.isInstanceOf(CampoInvalidoException.class);
		}
		assertThat(hallazgo.getEstado()).isEqualTo(EstadoHallazgo.PENDIENTE);
	}

	@Test
	void rechazarGuardaElMotivoYAvisaAQuienLoEscribio() {
		servicio.rechazar(HALLAZGO, new RevisarHallazgoRequest("  Es una política aprobada, no una deficiencia. ", VERSION));
		assertThat(hallazgo.getEstado()).isEqualTo(EstadoHallazgo.RECHAZADO);
		assertThat(hallazgo.getMotivoRechazo()).isEqualTo("Es una política aprobada, no una deficiencia.");
		verify(notificaciones).notificar(eq(AUTORA), eq(1L), eq(null),
				eq("Paola Guzmán rechazó un hallazgo que registraste: Es una política aprobada, no una deficiencia."));
	}

	@Test
	void siLoRechazaQuienLoEscribioNoSeAvisaASiMismo() {
		sesionDe(AUTORA, "Andrea Rocha");
		servicio.rechazar(HALLAZGO, new RevisarHallazgoRequest("Lo registré dos veces.", VERSION));
		verify(notificaciones, never()).notificar(anyLong(), anyLong(), any(), anyString());
	}

	@Test
	void elRechazadoQuedaComoRegistroNoSeEditaNiSeBorra() {
		hallazgo.setEstado(EstadoHallazgo.RECHAZADO);
		assertThatThrownBy(() -> servicio.actualizar(HALLAZGO, edicion("Otro texto")))
				.isInstanceOf(HallazgoRechazadoException.class);
		assertThatThrownBy(() -> servicio.eliminar(HALLAZGO)).isInstanceOf(HallazgoRechazadoException.class);
		verify(repositorio, never()).delete(any());
		assertThat(hallazgo.getCondicion()).isEqualTo("Las conciliaciones no tienen firma.");
	}

	@Test
	void unRechazadoPorErrorSePuedeAceptarDespues() {
		hallazgo.setEstado(EstadoHallazgo.RECHAZADO);
		hallazgo.setMotivoRechazo("Me equivoqué de hallazgo.");
		servicio.aceptar(HALLAZGO, new RevisarHallazgoRequest(null, VERSION));
		assertThat(hallazgo.getEstado()).isEqualTo(EstadoHallazgo.ACEPTADO);
		assertThat(hallazgo.getMotivoRechazo()).isNull();
	}

	@Test
	void editarElTextoDeUnoAceptadoLoVuelveAPendiente() {
		hallazgo.setEstado(EstadoHallazgo.ACEPTADO);
		hallazgo.setRevisadoPor(REVISORA);
		servicio.actualizar(HALLAZGO, edicion("Las conciliaciones de julio a septiembre no tienen firma."));
		assertThat(hallazgo.getEstado()).isEqualTo(EstadoHallazgo.PENDIENTE);
		assertThat(hallazgo.getRevisadoPor()).isNull();
	}

	@Test
	void guardarElMismoTextoNoLeQuitaLaAceptacion() {
		hallazgo.setEstado(EstadoHallazgo.ACEPTADO);
		servicio.actualizar(HALLAZGO, edicion("Las conciliaciones no tienen firma."));
		assertThat(hallazgo.getEstado()).isEqualTo(EstadoHallazgo.ACEPTADO);
	}

	@Test
	void cambiarElImpactoOLaMarcaDeUnoAceptadoLoVuelveAPendiente() {
		String texto = "Las conciliaciones no tienen firma.";
		hallazgo.setEstado(EstadoHallazgo.ACEPTADO);
		servicio.actualizar(HALLAZGO, new HallazgoRequest(texto, null, null, null, null, ImpactoHallazgo.ALTO, null, VERSION));
		assertThat(hallazgo.getEstado()).isEqualTo(EstadoHallazgo.PENDIENTE);
		assertThat(hallazgo.getImpacto()).isEqualTo(ImpactoHallazgo.ALTO);

		hallazgo.setEstado(EstadoHallazgo.ACEPTADO);
		servicio.actualizar(HALLAZGO, new HallazgoRequest(texto, null, null, null, null, ImpactoHallazgo.ALTO, true, VERSION));
		assertThat(hallazgo.getEstado()).isEqualTo(EstadoHallazgo.PENDIENTE);
		assertThat(hallazgo.isDebilidadControlInterno()).isTrue();
	}

	@Test
	void sinMarcaSeGuardaComoNoEsDebilidad() {
		hallazgo.setDebilidadControlInterno(true);
		servicio.actualizar(HALLAZGO, edicion("Las conciliaciones no tienen firma."));
		assertThat(hallazgo.isDebilidadControlInterno()).isFalse();
		assertThat(hallazgo.getImpacto()).isNull();
	}

	@Test
	void unaVersionViejaNoPisaLoQueGuardoOtro() {
		OffsetDateTime vieja = VERSION.minusMinutes(5);
		assertThatThrownBy(() -> servicio.aceptar(HALLAZGO, new RevisarHallazgoRequest(null, vieja)))
				.isInstanceOf(OptimisticLockingFailureException.class);
		assertThatThrownBy(() -> servicio.actualizar(HALLAZGO, new HallazgoRequest("x", null, null, null, null, null, null, vieja)))
				.isInstanceOf(OptimisticLockingFailureException.class);
		assertThat(hallazgo.getEstado()).isEqualTo(EstadoHallazgo.PENDIENTE);
	}
}
