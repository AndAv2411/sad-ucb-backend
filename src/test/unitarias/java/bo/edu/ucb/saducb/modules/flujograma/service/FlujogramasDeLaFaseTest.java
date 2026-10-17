package bo.edu.ucb.saducb.modules.flujograma.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import bo.edu.ucb.saducb.common.exception.FirmaBloqueadaException;
import bo.edu.ucb.saducb.modules.ciclo.entity.CicloAuditoria;
import bo.edu.ucb.saducb.modules.ciclo.repository.CicloAuditoriaRepository;
import bo.edu.ucb.saducb.modules.evidencia.entity.ContextoEvidencia;
import bo.edu.ucb.saducb.modules.evidencia.entity.Evidencia;
import bo.edu.ucb.saducb.modules.evidencia.repository.EvidenciaRepository;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.service.CondicionDeFirma.Firma;
import bo.edu.ucb.saducb.modules.flujograma.entity.EstadoFlujograma;
import bo.edu.ucb.saducb.modules.flujograma.entity.FlujogramaRevision;
import bo.edu.ucb.saducb.modules.flujograma.repository.FlujogramaRevisionRepository;
import bo.edu.ucb.saducb.modules.flujograma.service.FlujogramasDeLaFase.CicloConFlujograma;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Pruebas unitarias del estado del flujograma de cada ciclo de la 3.2 (V63, P8) y de las firmas que dependen de él,
 * con los repositorios simulados. La regla central: una decisión (aprobado o rechazado) vale solo si se tomó sobre los
 * mismos archivos vigentes de ahora; si cambió alguno, el ciclo vuelve a estar pendiente sin que nadie lo reinicie.
 */
class FlujogramasDeLaFaseTest {

	private static final long PROYECTO = 1L;
	private static final long FASE = 32L;

	private final EvidenciaRepository evidencias = mock(EvidenciaRepository.class);
	private final FlujogramaRevisionRepository revisiones = mock(FlujogramaRevisionRepository.class);
	private final CicloAuditoriaRepository ciclos = mock(CicloAuditoriaRepository.class);
	private final FlujogramasDeLaFase flujogramas = new FlujogramasDeLaFase(evidencias, revisiones, ciclos);
	private final FirmasDelFlujograma firmas = new FirmasDelFlujograma(flujogramas);

	private final List<Evidencia> vigentes = new ArrayList<>();
	private final List<FlujogramaRevision> decisiones = new ArrayList<>();
	private final List<CicloAuditoria> catalogo = new ArrayList<>();
	private Fase fase;

	@BeforeEach
	void escenario() {
		fase = new Fase(PROYECTO, (short) 3, "3.2", "Flujogramas", (short) 6);
		fase.setId(FASE);
		when(evidencias.buscar(eq(PROYECTO), eq(ContextoEvidencia.FLUJOGRAMA), any(), eq(FASE))).thenReturn(vigentes);
		when(revisiones.findByFaseId(FASE)).thenReturn(decisiones);
		when(ciclos.findAllById(anyIterable())).thenReturn(catalogo);
	}

	private void ciclo(long id, String nombre) {
		CicloAuditoria c = new CicloAuditoria();
		c.setId(id);
		c.setNombre(nombre);
		catalogo.add(c);
	}

	private void archivo(long id, Long cicloId) {
		Evidencia e = new Evidencia();
		e.setId(id);
		e.setCicloId(cicloId);
		vigentes.add(e);
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private void decision(long cicloId, EstadoFlujograma estado, List ids) {
		FlujogramaRevision r = new FlujogramaRevision();
		r.setFaseId(FASE);
		r.setCicloId(cicloId);
		r.setEstado(estado);
		r.setEvidenciaIds(ids);
		decisiones.add(r);
	}

	// ── El estado de cada ciclo ──────────────────────────────────────────────────────────────────────────────────

	@Test
	void unCicloConArchivosYSinDecisionEstaPendiente() {
		ciclo(1, "Ventas");
		archivo(10, 1L);
		assertThat(flujogramas.de(fase)).singleElement().satisfies(c -> {
			assertThat(c.estado()).isEqualTo(EstadoFlujograma.PENDIENTE);
			assertThat(c.revision()).isEmpty();
			assertThat(c.evidenciaIds()).containsExactly(10L);
		});
	}

	@Test
	void laDecisionValeSiSeTomoSobreLosMismosArchivos() {
		ciclo(1, "Ventas");
		archivo(11, 1L);
		archivo(10, 1L);
		decision(1, EstadoFlujograma.APROBADO, List.of(10L, 11L));
		CicloConFlujograma c = flujogramas.de(fase).get(0);
		assertThat(c.estado()).isEqualTo(EstadoFlujograma.APROBADO);
		assertThat(c.evidenciaIds()).as("ordenados").containsExactly(10L, 11L);
	}

	@Test
	void unArchivoNuevoDejaSinEfectoLaDecisionYVuelveAPendiente() {
		ciclo(1, "Ventas");
		archivo(10, 1L);
		archivo(12, 1L); // subido después de aprobar
		decision(1, EstadoFlujograma.APROBADO, List.of(10L));
		assertThat(flujogramas.de(fase).get(0).estado()).isEqualTo(EstadoFlujograma.PENDIENTE);
	}

	@Test
	void unArchivoBorradoTambienDejaSinEfectoLaDecision() {
		ciclo(1, "Ventas");
		archivo(10, 1L);
		decision(1, EstadoFlujograma.RECHAZADO, List.of(10L, 11L));
		assertThat(flujogramas.de(fase).get(0).estado()).isEqualTo(EstadoFlujograma.PENDIENTE);
	}

	@Test
	void losIdsGuardadosComoEnterosChicosSeComparanIgual() {
		// Jackson puede leer un número chico de la columna JSON como Integer: tiene que valer igual que un Long.
		assertThat(FlujogramasDeLaFase.comoIds(List.of(10, 11L))).containsExactlyInAnyOrder(10L, 11L);
		ciclo(1, "Ventas");
		archivo(10, 1L);
		decision(1, EstadoFlujograma.APROBADO, List.of(10));
		assertThat(flujogramas.de(fase).get(0).estado()).isEqualTo(EstadoFlujograma.APROBADO);
	}

	@Test
	void losArchivosSinCicloNoCuentan() {
		archivo(10, null);
		assertThat(flujogramas.de(fase)).isEmpty();
	}

	@Test
	void losCiclosVanPorNombreSinDistinguirMayusculas() {
		ciclo(1, "ventas");
		ciclo(2, "Compras");
		ciclo(3, "Nómina");
		archivo(10, 1L);
		archivo(20, 2L);
		archivo(30, 3L);
		assertThat(flujogramas.de(fase)).extracting(CicloConFlujograma::cicloNombre)
				.containsExactly("Compras", "Nómina", "ventas");
	}

	// ── Las firmas de la 3.2 ─────────────────────────────────────────────────────────────────────────────────────

	@Test
	void sinFlujogramasLa32SeFirmaComoAntes() {
		for (Firma firma : Firma.values()) {
			assertThatCode(() -> firmas.verificar(fase, firma)).doesNotThrowAnyException();
		}
	}

	@Test
	void conPendientesSePreparaPeroNoSeRevisa() {
		ciclo(1, "Ventas");
		archivo(10, 1L);
		assertThatCode(() -> firmas.verificar(fase, Firma.PREPARAR)).doesNotThrowAnyException();
		assertThatThrownBy(() -> firmas.verificar(fase, Firma.REVISAR))
				.isInstanceOf(FirmaBloqueadaException.class)
				.hasMessage("No se puede marcar como revisada la sub-fase: queda 1 flujograma pendiente de revisión "
						+ "(Ventas).");
	}

	@Test
	void unRechazadoBloqueaPrepararYPideCorregirlo() {
		ciclo(1, "Ventas");
		ciclo(2, "Compras");
		archivo(10, 1L);
		archivo(20, 2L);
		decision(1, EstadoFlujograma.RECHAZADO, List.of(10L));
		decision(2, EstadoFlujograma.APROBADO, List.of(20L));
		assertThatThrownBy(() -> firmas.verificar(fase, Firma.PREPARAR))
				.hasMessage("No se puede marcar como preparada la sub-fase: queda 1 flujograma rechazado (Ventas). "
						+ "Corrígelo antes de entregarla a revisión.");
	}

	@Test
	void todosAprobadosSeFirmaTodo() {
		ciclo(1, "Ventas");
		archivo(10, 1L);
		decision(1, EstadoFlujograma.APROBADO, List.of(10L));
		for (Firma firma : Firma.values()) {
			assertThatCode(() -> firmas.verificar(fase, firma)).doesNotThrowAnyException();
		}
	}

	@Test
	void otraSubFaseNoSeRevisa() {
		Fase otra = new Fase(PROYECTO, (short) 3, "3.1", "Cuestionarios", (short) 5);
		ciclo(1, "Ventas");
		archivo(10, 1L);
		assertThatCode(() -> firmas.verificar(otra, Firma.APROBAR)).doesNotThrowAnyException();
	}
}
