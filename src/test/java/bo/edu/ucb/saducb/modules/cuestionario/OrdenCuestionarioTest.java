package bo.edu.ucb.saducb.modules.cuestionario;

import static org.assertj.core.api.Assertions.assertThat;

import bo.edu.ucb.saducb.modules.cuestionario.entity.CuestionarioSeccion;
import bo.edu.ucb.saducb.modules.cuestionario.entity.PreguntaCuestionario;
import bo.edu.ucb.saducb.modules.cuestionario.service.OrdenCuestionario;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * La numeración del cuestionario (V61, V62) tiene que ser la misma en la pantalla y en el Word: este es el mismo caso que
 * «primero las sin sección y después cada sección en su orden, con numeración corrida» de
 * {@code src/lib/__tests__/cuestionarioOrden.spec.ts} del frontend. Si una cambia, la otra también.
 */
class OrdenCuestionarioTest {

	private static PreguntaCuestionario pregunta(long id, int orden, Long seccionId) {
		PreguntaCuestionario p = new PreguntaCuestionario();
		p.setId(id);
		p.setOrden(orden);
		p.setSeccionId(seccionId);
		return p;
	}

	private static CuestionarioSeccion seccion(long id, int orden) {
		CuestionarioSeccion s = new CuestionarioSeccion();
		s.setId(id);
		s.setOrden(orden);
		return s;
	}

	private static List<String> numeros(List<OrdenCuestionario.Grupo> grupos) {
		return grupos.stream()
				.map(g -> (g.seccion() == null ? "sin" : String.valueOf(g.seccion().getId())) + ":"
						+ String.join(",", g.preguntas().stream().map(i -> i.numero() + "·" + i.pregunta().getId()).toList()))
				.toList();
	}

	@Test
	void primeroLasSinSeccionYDespuesCadaSeccionEnSuOrdenConNumeracionCorrida() {
		List<OrdenCuestionario.Grupo> grupos = OrdenCuestionario.armar(
				List.of(pregunta(1, 3, 20L), pregunta(2, 1, 10L), pregunta(3, 2, null), pregunta(4, 1, null)),
				List.of(seccion(20, 2), seccion(10, 1)));
		assertThat(numeros(grupos)).containsExactly("sin:1·4,2·3", "10:3·2", "20:4·1");
	}

	@Test
	void unaPreguntaDeUnaSeccionQueYaNoEstaCuentaComoSinSeccionYLosGruposVaciosNoSalen() {
		List<OrdenCuestionario.Grupo> grupos = OrdenCuestionario.armar(
				List.of(pregunta(1, 1, 99L)), List.of(seccion(10, 1)));
		assertThat(numeros(grupos)).containsExactly("sin:1·1");
	}
}
