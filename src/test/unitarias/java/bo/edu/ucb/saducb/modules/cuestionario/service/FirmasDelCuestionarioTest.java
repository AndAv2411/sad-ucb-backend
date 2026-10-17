package bo.edu.ucb.saducb.modules.cuestionario.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import bo.edu.ucb.saducb.common.exception.FirmaBloqueadaException;
import bo.edu.ucb.saducb.modules.ciclo.entity.CicloAuditoria;
import bo.edu.ucb.saducb.modules.cuestionario.entity.CuestionarioRespuesta;
import bo.edu.ucb.saducb.modules.cuestionario.entity.EstadoPregunta;
import bo.edu.ucb.saducb.modules.cuestionario.entity.PreguntaCuestionario;
import bo.edu.ucb.saducb.modules.cuestionario.repository.CuestionarioRespuestaRepository;
import bo.edu.ucb.saducb.modules.cuestionario.repository.PreguntaCuestionarioRepository;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.service.CondicionDeFirma.Firma;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Pruebas unitarias de las firmas de la 3.1 según sus preguntas (V48 y V62), con los repositorios simulados:
 * «Preparado» solo se bloquea con rechazadas; «Revisado» y «Aprobado», además, con pendientes y con aprobadas sin
 * responder en el llenado. Se comprueba también el mensaje, que es lo que lee el estudiante.
 */
class FirmasDelCuestionarioTest {

	private static final long FASE = 31L;

	private final PreguntaCuestionarioRepository preguntas = mock(PreguntaCuestionarioRepository.class);
	private final CuestionarioRespuestaRepository respuestas = mock(CuestionarioRespuestaRepository.class);
	private final FirmasDelCuestionario firmas = new FirmasDelCuestionario(preguntas, respuestas);

	private final List<PreguntaCuestionario> lista = new ArrayList<>();
	private final List<CuestionarioRespuesta> respondidas = new ArrayList<>();
	private Fase fase;
	private long siguienteId = 1;

	@BeforeEach
	void escenario() {
		fase = new Fase(1L, (short) 3, "3.1", "Cuestionarios de control interno", (short) 5);
		fase.setId(FASE);
		when(preguntas.findByFaseIdOrderByCreadoEnAscIdAsc(FASE)).thenReturn(lista);
		when(respuestas.findByFaseId(FASE)).thenReturn(respondidas);
	}

	private PreguntaCuestionario pregunta(EstadoPregunta estado, String ciclo) {
		PreguntaCuestionario p = new PreguntaCuestionario();
		p.setId(siguienteId++);
		p.setEstado(estado);
		if (ciclo != null) {
			CicloAuditoria c = new CicloAuditoria();
			c.setNombre(ciclo);
			ReflectionTestUtils.setField(p, "ciclo", c);
		}
		lista.add(p);
		return p;
	}

	private void responder(PreguntaCuestionario p) {
		CuestionarioRespuesta r = new CuestionarioRespuesta();
		r.setPreguntaId(p.getId());
		respondidas.add(r);
	}

	@Test
	void otraSubFaseNiSeConsulta() {
		Fase otra = new Fase(1L, (short) 3, "3.2", "Flujogramas", (short) 6);
		firmas.verificar(otra, Firma.APROBAR);
		verifyNoInteractions(preguntas, respuestas);
	}

	@Test
	void sinPreguntasSeFirmaComoAntes() {
		for (Firma firma : Firma.values()) {
			assertThatCode(() -> firmas.verificar(fase, firma)).doesNotThrowAnyException();
		}
	}

	@Test
	void conPendientesSePreparaPeroNoSeRevisaNiSeAprueba() {
		pregunta(EstadoPregunta.PENDIENTE, "Ventas");
		pregunta(EstadoPregunta.PENDIENTE, "Compras");
		assertThatCode(() -> firmas.verificar(fase, Firma.PREPARAR)).doesNotThrowAnyException();
		assertThatThrownBy(() -> firmas.verificar(fase, Firma.REVISAR))
				.isInstanceOf(FirmaBloqueadaException.class)
				.hasMessage("No se puede marcar como revisada la sub-fase: en el cuestionario quedan 2 preguntas "
						+ "pendientes (Ventas: 1, Compras: 1).");
		assertThatThrownBy(() -> firmas.verificar(fase, Firma.APROBAR))
				.hasMessageStartingWith("No se puede aprobar la sub-fase");
	}

	@Test
	void unaRechazadaBloqueaInclusoPreparadoYPideCorregirla() {
		pregunta(EstadoPregunta.RECHAZADA, null);
		assertThatThrownBy(() -> firmas.verificar(fase, Firma.PREPARAR))
				.isInstanceOf(FirmaBloqueadaException.class)
				.hasMessage("No se puede marcar como preparada la sub-fase: en el cuestionario queda 1 pregunta "
						+ "rechazada (sin ciclo: 1). Corrígela antes de entregarla a revisión.");
	}

	@Test
	void variasRechazadasPidenCorregirlasEnPlural() {
		pregunta(EstadoPregunta.RECHAZADA, "Ventas");
		pregunta(EstadoPregunta.RECHAZADA, "Ventas");
		assertThatThrownBy(() -> firmas.verificar(fase, Firma.PREPARAR))
				.hasMessageEndingWith("2 preguntas rechazadas (Ventas: 2). Corrígelas antes de entregarla a revisión.");
	}

	@Test
	void lasAprobadasSinResponderBloqueanRevisarPeroNoPreparar() {
		PreguntaCuestionario respondida = pregunta(EstadoPregunta.APROBADA, "Ventas");
		pregunta(EstadoPregunta.APROBADA, "Ventas");
		responder(respondida);
		assertThatCode(() -> firmas.verificar(fase, Firma.PREPARAR)).doesNotThrowAnyException();
		assertThatThrownBy(() -> firmas.verificar(fase, Firma.REVISAR))
				.hasMessage("No se puede marcar como revisada la sub-fase: en el cuestionario queda 1 pregunta "
						+ "aprobada sin responder (Ventas: 1).");
	}

	@Test
	void todasAprobadasYRespondidasSeFirmaTodo() {
		responder(pregunta(EstadoPregunta.APROBADA, "Ventas"));
		responder(pregunta(EstadoPregunta.APROBADA, null));
		for (Firma firma : Firma.values()) {
			assertThatCode(() -> firmas.verificar(fase, firma)).doesNotThrowAnyException();
		}
	}

	@Test
	void elMensajeJuntaTodoLoQueFalta() {
		pregunta(EstadoPregunta.PENDIENTE, "Ventas");
		pregunta(EstadoPregunta.RECHAZADA, "Compras");
		pregunta(EstadoPregunta.APROBADA, "Ventas");
		assertThatThrownBy(() -> firmas.verificar(fase, Firma.APROBAR))
				.hasMessage("No se puede aprobar la sub-fase: en el cuestionario quedan 1 pregunta pendiente "
						+ "(Ventas: 1) y 1 pregunta rechazada (Compras: 1) y 1 pregunta aprobada sin responder "
						+ "(Ventas: 1).");
	}
}
