package bo.edu.ucb.saducb.modules.riesgo.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.modules.riesgo.dto.MaterialidadEspecificaDto;
import bo.edu.ucb.saducb.modules.riesgo.dto.MaterialidadRequest;
import bo.edu.ucb.saducb.modules.riesgo.dto.MaterialidadResponse;
import bo.edu.ucb.saducb.modules.riesgo.entity.Materialidad;
import bo.edu.ucb.saducb.modules.riesgo.entity.MaterialidadEspecifica;
import bo.edu.ucb.saducb.modules.riesgo.repository.MaterialidadEspecificaRepository;
import bo.edu.ucb.saducb.modules.riesgo.repository.MaterialidadRepository;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * Pruebas unitarias del cálculo de materialidad (4.1), con los repositorios simulados. Los valores esperados no salen
 * del código sino de los dos casos de la cátedra que el código cita como referencia:
 *
 * <ul>
 *   <li><b>BEBA</b>, que no redondea: base de ingresos 98.296.291,08 al 2 %, desempeño al 75 % (1.474.444,37) y la
 *       cuenta con saldo 10.255.048,79, cuya materialidad específica es 476.243,09.
 *   <li><b>MACOFI</b>, que sí redondea: global redondeada a 15.000, desempeño 11.250, desempeño redondeado a 11.300 y
 *       la cuenta con saldo 1.096.481 sobre un activo total de 2.238.364, con específica 7.908,86.
 * </ul>
 */
class MaterialidadServiceTest {

	private static final long FASE = 41L;

	private final MaterialidadRepository repositorio = mock(MaterialidadRepository.class);
	private final MaterialidadEspecificaRepository especificas = mock(MaterialidadEspecificaRepository.class);
	private final FaseService faseService = mock(FaseService.class);
	private final MaterialidadService servicio = new MaterialidadService(repositorio, especificas, faseService);
	private final List<MaterialidadEspecifica> guardadas = new ArrayList<>();

	@BeforeEach
	@SuppressWarnings("unchecked")
	void escenario() {
		ReflectionTestUtils.setField(servicio, "entityManager", mock(EntityManager.class));
		when(repositorio.findByFaseId(FASE)).thenReturn(Optional.empty());
		when(repositorio.saveAndFlush(any(Materialidad.class))).thenAnswer(i -> i.getArgument(0));
		when(especificas.saveAll(anyIterable())).thenAnswer(i -> {
			guardadas.clear();
			((Iterable<MaterialidadEspecifica>) i.getArgument(0)).forEach(guardadas::add);
			return guardadas;
		});
		when(especificas.findByMaterialidadIdOrderByOrden(any())).thenAnswer(i -> guardadas);
	}

	private static BigDecimal bd(String valor) {
		return new BigDecimal(valor);
	}

	/** Una solicitud con lo que importa para el cálculo; lo demás, vacío. */
	private static MaterialidadRequest solicitud(
			String valorBase, String rangoMin, String rangoMax, String porcentaje, String redondeado,
			String baseEspecifica, List<MaterialidadEspecificaDto> cuentas,
			String porcentajeDesempeno, String desempenoRedondeado, OffsetDateTime version) {
		return new MaterialidadRequest(
				false, "Ingresos", bd(valorBase), rangoMin == null ? null : bd(rangoMin),
				rangoMax == null ? null : bd(rangoMax), bd(porcentaje), redondeado == null ? null : bd(redondeado),
				baseEspecifica == null ? null : bd(baseEspecifica), cuentas, null, null,
				porcentajeDesempeno == null ? null : bd(porcentajeDesempeno),
				desempenoRedondeado == null ? null : bd(desempenoRedondeado), null, null, null, null, version);
	}

	/** Con el umbral de errores claramente insignificantes (V68) y su justificación. */
	private static MaterialidadRequest conUmbral(String valorBase, String porcentaje, String redondeado, String insignificante) {
		return new MaterialidadRequest(
				false, "Ingresos", bd(valorBase), null, null, bd(porcentaje), redondeado == null ? null : bd(redondeado),
				null, null, null, null, null, null, null, null, "Los ingresos son estables.", bd(insignificante), null);
	}

	@Test
	void casoBebaSinRedondeo() {
		MaterialidadResponse r = servicio.actualizar(FASE, solicitud(
				"98296291.08", "1", "3", "0.02", null, "98296291.08",
				List.of(new MaterialidadEspecificaDto("Cuentas por cobrar", bd("10255048.79"), (short) 1)),
				"0.75", null, null));

		assertThat(r.valorCalculado()).isEqualByComparingTo("1965925.82");
		assertThat(r.materialidadCriterioMin()).as("1 % de la base").isEqualByComparingTo("982962.91");
		assertThat(r.materialidadCriterioMax()).as("3 % de la base").isEqualByComparingTo("2948888.73");
		// Sin redondeo, el desempeño sale de la global calculada.
		assertThat(r.valorDesempenoCalculado()).isEqualByComparingTo("1474444.37");
		assertThat(r.materialidadesEspecificas()).singleElement()
				.satisfies(e -> assertThat(e.materialidad()).isEqualByComparingTo("476243.09"));
	}

	@Test
	void casoMacofiConRedondeo() {
		MaterialidadResponse r = servicio.actualizar(FASE, solicitud(
				"2238364", "0.5", "1", "0.007", "15000", "2238364",
				List.of(new MaterialidadEspecificaDto("Cuentas por cobrar", bd("1096481"), (short) 1)),
				"0.75", "11300", null));

		assertThat(r.valorCalculado()).isEqualByComparingTo("15668.55");
		// Con redondeo, manda el redondeo: 15.000 × 75 %.
		assertThat(r.valorDesempenoCalculado()).isEqualByComparingTo("11250.00");
		// Y la específica usa el desempeño redondeado (11.300) si lo hay.
		assertThat(r.materialidadesEspecificas()).singleElement()
				.satisfies(e -> assertThat(e.materialidad()).isEqualByComparingTo("7908.86"));
	}

	@Test
	void elPorcentajeTieneQueCaerDentroDelRangoConLosBordesIncluidos() {
		assertThatThrownBy(() -> servicio.actualizar(FASE, solicitud(
						"1000000", "1", "3", "0.05", null, null, null, null, null, null)))
				.isInstanceOf(CampoInvalidoException.class)
				.hasMessageContaining("El % seleccionado (5 %) tiene que estar dentro del rango PIE (1 % – 3 %).");
		verify(repositorio, never()).saveAndFlush(any());

		MaterialidadResponse borde = servicio.actualizar(FASE, solicitud(
				"1000000", "1", "3", "0.03", null, null, null, null, null, null));
		assertThat(borde.valorCalculado()).isEqualByComparingTo("30000.00");
	}

	@Test
	void conElRangoInvertidoOIncompletoNoSeValidaElPorcentaje() {
		MaterialidadResponse invertido = servicio.actualizar(FASE, solicitud(
				"1000000", "3", "1", "0.05", null, null, null, null, null, null));
		assertThat(invertido.valorCalculado()).isEqualByComparingTo("50000.00");
		MaterialidadResponse sinRango = servicio.actualizar(FASE, solicitud(
				"1000000", null, null, "0.05", null, null, null, null, null, null));
		assertThat(sinRango.materialidadCriterioMin()).isNull();
	}

	@Test
	void sinBaseDeLaEspecificaNoSeInventaUnCero() {
		MaterialidadResponse r = servicio.actualizar(FASE, solicitud(
				"1000000", null, null, "0.02", null, null,
				List.of(new MaterialidadEspecificaDto("Inventarios", bd("50000"), (short) 1)),
				"0.75", null, null));
		assertThat(r.materialidadesEspecificas()).singleElement()
				.satisfies(e -> assertThat(e.materialidad()).isNull());
	}

	@Test
	void unaVersionViejaNoPisaLoQueGuardoOtro() {
		Materialidad guardada = new Materialidad();
		guardada.setFaseId(FASE);
		guardada.setActualizadoEn(OffsetDateTime.parse("2026-10-16T10:00:00Z"));
		when(repositorio.findByFaseId(FASE)).thenReturn(Optional.of(guardada));
		assertThatThrownBy(() -> servicio.actualizar(FASE, solicitud(
						"1000000", null, null, "0.02", null, null, null, null, null,
						OffsetDateTime.parse("2026-10-16T09:00:00Z"))))
				.isInstanceOf(OptimisticLockingFailureException.class);
		verify(repositorio, never()).saveAndFlush(any());
	}

	@Test
	void elUmbralSaleDeLaMaterialidadGlobalRedondeadaSiLaHay() {
		MaterialidadResponse sinRedondeo = servicio.actualizar(FASE, conUmbral("1000000", "0.02", null, "0.05"));
		assertThat(sinRedondeo.valorInsignificante()).as("5 % de 20.000").isEqualByComparingTo("1000.00");
		assertThat(sinRedondeo.justificacion()).isEqualTo("Los ingresos son estables.");

		MaterialidadResponse conRedondeo = servicio.actualizar(FASE, conUmbral("1000000", "0.02", "15000", "0.03"));
		assertThat(conRedondeo.valorInsignificante()).as("3 % de 15.000").isEqualByComparingTo("450.00");
	}

	@Test
	void elUmbralTieneQueEstarEntreUnoYCincoPorCiento() {
		assertThatThrownBy(() -> servicio.actualizar(FASE, conUmbral("1000000", "0.02", null, "0.06")))
				.isInstanceOf(CampoInvalidoException.class)
				.hasMessageContaining("(6 %) tiene que estar dentro del rango permitido (1 % – 5 %).");
		assertThatThrownBy(() -> servicio.actualizar(FASE, conUmbral("1000000", "0.02", null, "0.005")))
				.isInstanceOf(CampoInvalidoException.class);
		verify(repositorio, never()).saveAndFlush(any());

		MaterialidadResponse borde = servicio.actualizar(FASE, conUmbral("1000000", "0.02", null, "0.01"));
		assertThat(borde.valorInsignificante()).isEqualByComparingTo("200.00");
	}

	@Test
	void guardarMarcaLaSubFaseComoEditada() {
		servicio.actualizar(FASE, solicitud("1000000", null, null, "0.02", null, null, null, null, null, null));
		verify(faseService).registrarEdicion(FASE);
	}
}
