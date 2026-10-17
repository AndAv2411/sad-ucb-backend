package bo.edu.ucb.saducb.modules.fase.service;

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

import bo.edu.ucb.saducb.common.exception.FirmaBloqueadaException;
import bo.edu.ucb.saducb.common.exception.TransicionInvalidaException;
import bo.edu.ucb.saducb.modules.actividad.service.ActividadProyectoService;
import bo.edu.ucb.saducb.modules.fase.entity.EstadoFase;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.entity.FaseHistorial;
import bo.edu.ucb.saducb.modules.fase.repository.FaseHistorialRepository;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.notificacion.service.NotificacionService;
import bo.edu.ucb.saducb.modules.proyecto.entity.EstadoProyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.ProyectoMiembro;
import bo.edu.ucb.saducb.modules.proyecto.entity.RolProyecto;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoMiembroRepository;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoRepository;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;

/**
 * Pruebas unitarias de la máquina de estados de las sub-fases (HANDOFF §6), sin Spring ni base: los repositorios son
 * dobles de Mockito. Cubren qué transición se permite desde qué estado, qué datos limpia cada firma, que una condición
 * de contenido que bloquea deja todo como estaba, a quién se avisa y cómo queda el estado del proyecto.
 *
 * <p>No cubren lo que solo existe con Spring: {@code @Transactional}, {@code @Auditable} y los permisos por rol, que
 * están en las pruebas de integración ({@code FaseControllerTest}).
 */
class FaseServiceTest {

	private static final long PROYECTO = 10L;
	private static final long FASE = 100L;
	private static final long ACTOR = 1L;

	private final FaseRepository faseRepository = mock(FaseRepository.class);
	private final FaseHistorialRepository historialRepository = mock(FaseHistorialRepository.class);
	private final ProyectoRepository proyectoRepository = mock(ProyectoRepository.class);
	private final ProyectoMiembroRepository miembroRepository = mock(ProyectoMiembroRepository.class);
	private final NotificacionService notificaciones = mock(NotificacionService.class);
	private final UsuarioRepository usuarioRepository = mock(UsuarioRepository.class);
	private final ActividadProyectoService actividad = mock(ActividadProyectoService.class);
	private final List<CondicionDeFirma> condiciones = new ArrayList<>();
	private final FaseService servicio = new FaseService(
			faseRepository, historialRepository, proyectoRepository, miembroRepository, notificaciones,
			usuarioRepository, condiciones, actividad);

	private final Proyecto proyecto = new Proyecto();
	private Fase fase;

	@BeforeEach
	void escenario() {
		proyecto.setId(PROYECTO);
		fase = new Fase(PROYECTO, (short) 1, "1.1", "Entorno externo", (short) 1);
		fase.setId(FASE);
		when(faseRepository.findById(FASE)).thenReturn(Optional.of(fase));
		when(faseRepository.findByProyectoIdOrderByOrden(PROYECTO)).thenReturn(List.of(fase));
		when(proyectoRepository.findById(PROYECTO)).thenReturn(Optional.of(proyecto));
		when(miembroRepository.findByProyectoId(PROYECTO)).thenReturn(equipo(
				RolProyecto.SOCIO, RolProyecto.GERENTE, RolProyecto.SENIOR, RolProyecto.JUNIOR));
	}

	/** Un miembro por rol; el id es la posición + 1, así que el primero (id 1) es el actor de las pruebas. */
	private static List<ProyectoMiembro> equipo(RolProyecto... roles) {
		List<ProyectoMiembro> miembros = new ArrayList<>();
		for (int i = 0; i < roles.length; i++) {
			miembros.add(new ProyectoMiembro(PROYECTO, (long) i + 1, roles[i]));
		}
		return miembros;
	}

	private void enEstado(EstadoFase estado) {
		fase.setEstado(estado);
	}

	// ── Preparar ─────────────────────────────────────────────────────────────────────────────────────────────────

	@Test
	void sePreparaDesdePorIniciarEnProcesoUObservado() {
		for (EstadoFase desde : Arrays.asList(null, EstadoFase.EN_PROCESO, EstadoFase.OBSERVADO)) {
			enEstado(desde);
			servicio.preparar(FASE, ACTOR);
			assertThat(fase.getEstado()).as("desde %s", desde).isEqualTo(EstadoFase.PREPARADO);
			assertThat(fase.getPreparadoPor()).isEqualTo(ACTOR);
			assertThat(fase.getPreparadoEn()).isNotNull();
		}
	}

	@ParameterizedTest
	@EnumSource(value = EstadoFase.class, names = {"PREPARADO", "REVISADO", "APROBADO"})
	void noSePreparaLoQueYaEstaEnRevisionOAprobado(EstadoFase desde) {
		enEstado(desde);
		assertThatThrownBy(() -> servicio.preparar(FASE, ACTOR)).isInstanceOf(TransicionInvalidaException.class);
		assertThat(fase.getEstado()).isEqualTo(desde);
		verify(historialRepository, never()).save(any());
	}

	@Test
	void prepararDeNuevoBorraLaRevisionDeLaVueltaAnterior() {
		enEstado(EstadoFase.OBSERVADO);
		fase.setRevisadoPor(7L);
		servicio.preparar(FASE, ACTOR);
		assertThat(fase.getRevisadoPor()).isNull();
		assertThat(fase.getRevisadoEn()).isNull();
	}

	@Test
	void prepararAvisaALosRevisoresDeOficioYNoAlActor() {
		enEstado(EstadoFase.EN_PROCESO);
		when(miembroRepository.findByProyectoId(PROYECTO)).thenReturn(equipo(
				RolProyecto.GERENTE, RolProyecto.SUPERVISOR, RolProyecto.SOCIO, RolProyecto.SENIOR));
		servicio.preparar(FASE, ACTOR);
		// El actor (id 1) es el gerente: el aviso le llega solo al supervisor (id 2), no al socio ni al senior.
		verify(notificaciones).notificar(eq(2L), eq(PROYECTO), eq(FASE), anyString());
		verify(notificaciones, never()).notificar(eq(1L), anyLong(), any(), anyString());
		verify(notificaciones, never()).notificar(eq(3L), anyLong(), any(), anyString());
		verify(notificaciones, never()).notificar(eq(4L), anyLong(), any(), anyString());
	}

	@Test
	void sinGerenteNiSupervisorElAvisoDeRevisionLeLlegaAlSocio() {
		enEstado(EstadoFase.EN_PROCESO);
		when(miembroRepository.findByProyectoId(PROYECTO)).thenReturn(equipo(RolProyecto.SENIOR, RolProyecto.SOCIO));
		servicio.preparar(FASE, ACTOR);
		verify(notificaciones).notificar(eq(2L), eq(PROYECTO), eq(FASE), anyString());
	}

	// ── Condiciones de contenido (3.1 y 3.2) ─────────────────────────────────────────────────────────────────────

	@Test
	void unaCondicionDeContenidoQueBloqueaDejaTodoComoEstaba() {
		enEstado(EstadoFase.EN_PROCESO);
		condiciones.add((f, firma) -> {
			throw new FirmaBloqueadaException("quedan 2 preguntas rechazadas");
		});
		assertThatThrownBy(() -> servicio.preparar(FASE, ACTOR)).isInstanceOf(FirmaBloqueadaException.class);
		assertThat(fase.getEstado()).isEqualTo(EstadoFase.EN_PROCESO);
		assertThat(fase.getPreparadoPor()).isNull();
		verify(historialRepository, never()).save(any());
		verify(notificaciones, never()).notificar(anyLong(), anyLong(), any(), anyString());
	}

	@Test
	void cadaFirmaConsultaLasCondicionesConSuNombre() {
		List<CondicionDeFirma.Firma> consultadas = new ArrayList<>();
		condiciones.add((f, firma) -> consultadas.add(firma));
		enEstado(EstadoFase.EN_PROCESO);
		servicio.preparar(FASE, ACTOR);
		servicio.revisar(FASE, ACTOR);
		servicio.aprobar(FASE, ACTOR);
		assertThat(consultadas).containsExactly(
				CondicionDeFirma.Firma.PREPARAR, CondicionDeFirma.Firma.REVISAR, CondicionDeFirma.Firma.APROBAR);
	}

	@Test
	void observarRetirarYDeshacerNoConsultanLasCondiciones() {
		condiciones.add((f, firma) -> {
			throw new FirmaBloqueadaException("bloqueada");
		});
		enEstado(EstadoFase.PREPARADO);
		servicio.retirar(FASE, ACTOR);
		enEstado(EstadoFase.REVISADO);
		servicio.deshacerRevision(FASE, ACTOR);
		servicio.observar(FASE, ACTOR, "Falta el marco normativo.");
		assertThat(fase.getEstado()).isEqualTo(EstadoFase.OBSERVADO);
	}

	// ── Revisar, deshacer y aprobar ──────────────────────────────────────────────────────────────────────────────

	@ParameterizedTest
	@EnumSource(value = EstadoFase.class, names = {"EN_PROCESO", "REVISADO", "APROBADO", "OBSERVADO"})
	void soloSeRevisaLoPreparado(EstadoFase desde) {
		enEstado(desde);
		assertThatThrownBy(() -> servicio.revisar(FASE, ACTOR)).isInstanceOf(TransicionInvalidaException.class);
	}

	@Test
	void revisarDejaLaFirmaDelRevisor() {
		enEstado(EstadoFase.PREPARADO);
		servicio.revisar(FASE, 2L);
		assertThat(fase.getEstado()).isEqualTo(EstadoFase.REVISADO);
		assertThat(fase.getRevisadoPor()).isEqualTo(2L);
		assertThat(fase.getRevisadoEn()).isNotNull();
	}

	@Test
	void deshacerLaRevisionVuelveAPreparadoYLaMarcaComoRetirada() {
		enEstado(EstadoFase.REVISADO);
		fase.setRevisadoPor(2L);
		servicio.deshacerRevision(FASE, 2L);
		assertThat(fase.getEstado()).isEqualTo(EstadoFase.PREPARADO);
		assertThat(fase.getRevisadoPor()).isNull();
		ArgumentCaptor<FaseHistorial> historial = ArgumentCaptor.forClass(FaseHistorial.class);
		verify(historialRepository).save(historial.capture());
		assertThat(historial.getValue().isRetirada()).isTrue();
	}

	@ParameterizedTest
	@EnumSource(value = EstadoFase.class, names = {"PREPARADO", "APROBADO", "OBSERVADO", "EN_PROCESO"})
	void soloSeDeshaceUnaRevisionYSoloSeApruebaLoRevisado(EstadoFase desde) {
		enEstado(desde);
		assertThatThrownBy(() -> servicio.deshacerRevision(FASE, ACTOR)).isInstanceOf(TransicionInvalidaException.class);
		assertThatThrownBy(() -> servicio.aprobar(FASE, ACTOR)).isInstanceOf(TransicionInvalidaException.class);
	}

	@Test
	void aprobarEsTerminalYBorraLaObservacionVieja() {
		enEstado(EstadoFase.REVISADO);
		fase.setComentarioObservacion("Una observación ya corregida");
		servicio.aprobar(FASE, 3L);
		assertThat(fase.getEstado()).isEqualTo(EstadoFase.APROBADO);
		assertThat(fase.getAprobadoPor()).isEqualTo(3L);
		assertThat(fase.getComentarioObservacion()).isNull();
		// Lo aprobado no se prepara, ni se observa, ni se edita.
		assertThatThrownBy(() -> servicio.preparar(FASE, ACTOR)).isInstanceOf(TransicionInvalidaException.class);
		assertThatThrownBy(() -> servicio.observar(FASE, ACTOR, "x")).isInstanceOf(TransicionInvalidaException.class);
		assertThatThrownBy(() -> servicio.registrarEdicion(FASE)).isInstanceOf(TransicionInvalidaException.class);
	}

	// ── Observar y retirar ───────────────────────────────────────────────────────────────────────────────────────

	@Test
	void observarDesdePreparadoORevisadoGuardaElComentarioYBorraLaRevision() {
		for (EstadoFase desde : List.of(EstadoFase.PREPARADO, EstadoFase.REVISADO)) {
			enEstado(desde);
			fase.setRevisadoPor(2L);
			servicio.observar(FASE, 2L, "La reunión de cierre queda antes del fin del campo.");
			assertThat(fase.getEstado()).isEqualTo(EstadoFase.OBSERVADO);
			assertThat(fase.getComentarioObservacion()).isEqualTo("La reunión de cierre queda antes del fin del campo.");
			assertThat(fase.getObservadoPor()).isEqualTo(2L);
			assertThat(fase.getRevisadoPor()).isNull();
		}
	}

	@Test
	void observarAvisaAQuienLaElaboroYAlEquipoOperativo() {
		enEstado(EstadoFase.PREPARADO);
		when(miembroRepository.findByProyectoId(PROYECTO)).thenReturn(equipo(
				RolProyecto.SOCIO, RolProyecto.GERENTE, RolProyecto.JUNIOR, RolProyecto.SUPERVISOR));
		fase.setPreparadoPor(4L); // la elaboró el supervisor, que no es operativo
		servicio.observar(FASE, 2L, "Falta el marco normativo.");
		verify(notificaciones).notificar(eq(3L), eq(PROYECTO), eq(FASE), anyString()); // junior
		verify(notificaciones).notificar(eq(4L), eq(PROYECTO), eq(FASE), anyString()); // quien la elaboró
		verify(notificaciones, never()).notificar(eq(1L), anyLong(), any(), anyString()); // socio
		verify(notificaciones, never()).notificar(eq(2L), anyLong(), any(), anyString()); // el gerente, que observó
	}

	@Test
	void noSeObservaLoQueNoEstaEnRevision() {
		for (EstadoFase desde : Arrays.asList(null, EstadoFase.EN_PROCESO, EstadoFase.OBSERVADO, EstadoFase.APROBADO)) {
			enEstado(desde);
			assertThatThrownBy(() -> servicio.observar(FASE, ACTOR, "x"))
					.as("desde %s", desde)
					.isInstanceOf(TransicionInvalidaException.class);
		}
	}

	@Test
	void retirarVuelveAEnProcesoSiNoHabiaObservacion() {
		enEstado(EstadoFase.PREPARADO);
		fase.setPreparadoPor(ACTOR);
		servicio.retirar(FASE, ACTOR);
		assertThat(fase.getEstado()).isEqualTo(EstadoFase.EN_PROCESO);
		assertThat(fase.getPreparadoPor()).isNull();
	}

	@Test
	void retirarVuelveAObservadoSiLaObservacionSeguiaSinCorregir() {
		enEstado(EstadoFase.PREPARADO);
		fase.setComentarioObservacion("Falta el marco normativo.");
		servicio.retirar(FASE, ACTOR);
		assertThat(fase.getEstado()).isEqualTo(EstadoFase.OBSERVADO);
		assertThat(fase.getComentarioObservacion()).isEqualTo("Falta el marco normativo.");
	}

	@ParameterizedTest
	@EnumSource(value = EstadoFase.class, names = {"EN_PROCESO", "REVISADO", "APROBADO", "OBSERVADO"})
	void soloSeRetiraLoPreparado(EstadoFase desde) {
		enEstado(desde);
		assertThatThrownBy(() -> servicio.retirar(FASE, ACTOR)).isInstanceOf(TransicionInvalidaException.class);
	}

	// ── Guardar contenido ────────────────────────────────────────────────────────────────────────────────────────

	@Test
	void elPrimerGuardadoPasaLaSubFaseAEnProceso() {
		enEstado(null);
		servicio.registrarEdicion(FASE);
		assertThat(fase.getEstado()).isEqualTo(EstadoFase.EN_PROCESO);
	}

	@Test
	void guardarEnUnaObservadaNoLaSacaDeObservada() {
		enEstado(EstadoFase.OBSERVADO);
		servicio.registrarEdicion(FASE);
		assertThat(fase.getEstado()).isEqualTo(EstadoFase.OBSERVADO);
	}

	@ParameterizedTest
	@EnumSource(value = EstadoFase.class, names = {"REVISADO", "APROBADO"})
	void loRevisadoOAprobadoNoSeEdita(EstadoFase estado) {
		enEstado(estado);
		assertThatThrownBy(() -> servicio.registrarEdicion(FASE)).isInstanceOf(TransicionInvalidaException.class);
		assertThatThrownBy(() -> servicio.validarNoAprobada(FASE)).isInstanceOf(TransicionInvalidaException.class);
	}

	// ── Estado del proyecto ──────────────────────────────────────────────────────────────────────────────────────

	@Test
	void elEstadoDelProyectoSaleDeSusSubFases() {
		Fase otra = new Fase(PROYECTO, (short) 1, "1.2", "Naturaleza de la entidad", (short) 2);
		when(faseRepository.findByProyectoIdOrderByOrden(PROYECTO)).thenReturn(List.of(fase, otra));

		enEstado(null);
		servicio.registrarEdicion(FASE);
		assertThat(proyecto.getEstado()).isEqualTo(EstadoProyecto.EN_PROCESO);

		servicio.preparar(FASE, ACTOR);
		assertThat(proyecto.getEstado()).isEqualTo(EstadoProyecto.EN_REVISION);

		servicio.revisar(FASE, ACTOR);
		servicio.aprobar(FASE, ACTOR);
		assertThat(proyecto.getEstado()).as("una aprobada y otra por iniciar").isEqualTo(EstadoProyecto.EN_PROCESO);

		otra.setEstado(EstadoFase.APROBADO);
		enEstado(EstadoFase.REVISADO);
		servicio.aprobar(FASE, ACTOR);
		assertThat(proyecto.getEstado()).isEqualTo(EstadoProyecto.TERMINADO);
	}

	// ── Recordatorio ─────────────────────────────────────────────────────────────────────────────────────────────

	@Test
	void elRecordatorioCuentaLasPorIniciarEnProcesoYObservadasYAvisaALosOperativos() {
		Fase enProceso = new Fase(PROYECTO, (short) 1, "1.2", "Naturaleza", (short) 2);
		enProceso.setEstado(EstadoFase.EN_PROCESO);
		Fase observada = new Fase(PROYECTO, (short) 2, "2.1", "Alcance", (short) 3);
		observada.setEstado(EstadoFase.OBSERVADO);
		Fase preparada = new Fase(PROYECTO, (short) 2, "2.2", "Tiempo", (short) 4);
		preparada.setEstado(EstadoFase.PREPARADO);
		enEstado(null);
		when(faseRepository.findByProyectoIdOrderByOrden(PROYECTO)).thenReturn(List.of(fase, enProceso, observada, preparada));

		var respuesta = servicio.recordarPendientes(PROYECTO, "Paola");

		assertThat(respuesta.fasesPendientes()).containsExactly("1.1", "1.2", "2.1");
		assertThat(respuesta.avisados()).isEqualTo(2);
		// El equipo de escenario() tiene un senior (id 3) y un junior (id 4).
		verify(notificaciones).notificar(eq(3L), eq(PROYECTO), eq(null), eq(
				"Recordatorio de Paola: faltan preparar las sub-fases 1.1, 1.2, 2.1."));
		verify(notificaciones).notificar(eq(4L), eq(PROYECTO), eq(null), anyString());
		verify(notificaciones, never()).notificar(eq(1L), anyLong(), any(), anyString());
	}
}
