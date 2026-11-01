package bo.edu.ucb.saducb.shared.ia;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import bo.edu.ucb.saducb.common.exception.LimiteConsultasIaException;
import org.junit.jupiter.api.Test;

/** El tope de consultas a la IA por proyecto: se llega justo en el límite, y 0 significa sin límite. */
class LimiteConsultasIaTest {

	private static final long PROYECTO = 7L;

	private static LimiteConsultasIa conUsadas(long usadas, int limite) {
		RagConsultaLogRepository registro = mock(RagConsultaLogRepository.class);
		when(registro.countByProyectoId(anyLong())).thenReturn(usadas);
		return new LimiteConsultasIa(registro, limite);
	}

	@Test
	void dejaPasarLaUltimaConsultaYRechazaLaSiguiente() {
		assertThatCode(() -> conUsadas(9, 10).validar(PROYECTO)).doesNotThrowAnyException();
		assertThatThrownBy(() -> conUsadas(10, 10).validar(PROYECTO))
				.isInstanceOf(LimiteConsultasIaException.class)
				.hasMessageContaining("sus 10 consultas");
	}

	@Test
	void conLimiteCeroNoRechazaNunca() {
		assertThatCode(() -> conUsadas(5000, 0).validar(PROYECTO)).doesNotThrowAnyException();
		assertThat(conUsadas(5000, 0).uso(PROYECTO)).isEqualTo(new UsoConsultasIa(5000, 0, 0));
	}

	@Test
	void lasRestantesNoBajanDeCero() {
		assertThat(conUsadas(3, 10).uso(PROYECTO)).isEqualTo(new UsoConsultasIa(3, 10, 7));
		// Un proyecto que ya había consultado de más cuando se puso el límite.
		assertThat(conUsadas(14, 10).uso(PROYECTO)).isEqualTo(new UsoConsultasIa(14, 10, 0));
	}

	@Test
	void unLimiteNegativoSeTrataComoSinLimite() {
		assertThatCode(() -> conUsadas(99, -1).validar(PROYECTO)).doesNotThrowAnyException();
	}
}
