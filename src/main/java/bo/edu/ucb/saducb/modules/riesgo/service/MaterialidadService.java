package bo.edu.ucb.saducb.modules.riesgo.service;

import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.modules.riesgo.dto.MaterialidadEspecificaDto;
import bo.edu.ucb.saducb.modules.riesgo.dto.MaterialidadRequest;
import bo.edu.ucb.saducb.modules.riesgo.dto.MaterialidadResponse;
import bo.edu.ucb.saducb.modules.riesgo.entity.Materialidad;
import bo.edu.ucb.saducb.modules.riesgo.entity.MaterialidadEspecifica;
import bo.edu.ucb.saducb.modules.riesgo.repository.MaterialidadEspecificaRepository;
import bo.edu.ucb.saducb.modules.riesgo.repository.MaterialidadRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MaterialidadService {

	/** El umbral de errores claramente insignificantes (V68), en puntos porcentuales de la materialidad global. */
	private static final BigDecimal INSIGNIFICANTE_MIN = BigDecimal.ONE;
	private static final BigDecimal INSIGNIFICANTE_MAX = BigDecimal.valueOf(5);

	private final MaterialidadRepository materialidadRepository;
	private final MaterialidadEspecificaRepository especificaRepository;
	private final FaseService faseService;

	@PersistenceContext
	private EntityManager entityManager;

	public MaterialidadService(
			MaterialidadRepository materialidadRepository,
			MaterialidadEspecificaRepository especificaRepository,
			FaseService faseService) {
		this.materialidadRepository = materialidadRepository;
		this.especificaRepository = especificaRepository;
		this.faseService = faseService;
	}

	@Transactional(readOnly = true)
	public MaterialidadResponse obtener(Long faseId) {
		return materialidadRepository.findByFaseId(faseId).map(this::responder).orElseGet(MaterialidadResponse::vacio);
	}

	@Transactional
	public MaterialidadResponse actualizar(Long faseId, MaterialidadRequest request) {
		faseService.registrarEdicion(faseId);
		validarDentroDelRango(
				"porcentajeSeleccionado", "% seleccionado", "rango PIE",
				request.porcentajeSeleccionado(), request.rangoPieMin(), request.rangoPieMax());
		validarDentroDelRango(
				"porcentajeDesempeno", "% de desempeño", "rango de desempeño",
				request.porcentajeDesempeno(), request.rangoDesempenoMin(), request.rangoDesempenoMax());
		validarDentroDelRango(
				"porcentajeInsignificante", "% del umbral de errores claramente insignificantes", "rango permitido",
				request.porcentajeInsignificante(), INSIGNIFICANTE_MIN, INSIGNIFICANTE_MAX);

		Materialidad m = materialidadRepository.findByFaseId(faseId).orElseGet(() -> {
			Materialidad nueva = new Materialidad();
			nueva.setFaseId(faseId);
			return nueva;
		});
		if (request.version() != null && !Objects.equals(request.version(), m.getActualizadoEn())) {
			throw new OptimisticLockingFailureException(
					"La versión enviada para la materialidad de la fase " + faseId + " no coincide con la actual.");
		}

		m.setEmpresaPie(request.empresaPie());
		m.setPuntoReferencia(request.puntoReferencia());
		m.setValorBase(request.valorBase());
		m.setRangoPieMin(request.rangoPieMin());
		m.setRangoPieMax(request.rangoPieMax());
		m.setPorcentajeSeleccionado(request.porcentajeSeleccionado());
		m.setValorRedondeado(request.valorRedondeado());
		m.setBaseMaterialidadEspecifica(request.baseMaterialidadEspecifica());
		m.setRangoDesempenoMin(request.rangoDesempenoMin());
		m.setRangoDesempenoMax(request.rangoDesempenoMax());
		m.setPorcentajeDesempeno(request.porcentajeDesempeno());
		m.setValorDesempenoRedondeado(request.valorDesempenoRedondeado());
		m.setResultadoNormalizado(request.resultadoNormalizado());
		m.setResultadoNormalizadoDesempeno(request.resultadoNormalizadoDesempeno());
		m.setJustificacion(request.justificacion());
		m.setPorcentajeInsignificante(request.porcentajeInsignificante());

		// porcentajeSeleccionado/porcentajeDesempeno son fracciones (0.05 = 5%), pero rangoPieMin/Max
		// están en puntos porcentuales (3.00 = 3%) tal cual aparecen en el Excel de referencia — por
		// eso el rango se divide entre 100 antes de multiplicar, y el porcentaje seleccionado no.
		m.setValorCalculado(multiplicar(request.valorBase(), request.porcentajeSeleccionado()));
		m.setMaterialidadCriterioMin(multiplicarPorcentajePuntos(request.valorBase(), request.rangoPieMin()));
		m.setMaterialidadCriterioMax(multiplicarPorcentajePuntos(request.valorBase(), request.rangoPieMax()));
		m.setValorDesempenoCalculado(
				multiplicar(baseDeDesempeno(request, m.getValorCalculado()), request.porcentajeDesempeno()));
		// El umbral sale de la misma materialidad global que el desempeño: la redondeada si la hay.
		m.setValorInsignificante(
				multiplicar(baseDeDesempeno(request, m.getValorCalculado()), request.porcentajeInsignificante()));

		m = materialidadRepository.saveAndFlush(m);
		guardarEspecificas(m.getId(), request.materialidadesEspecificas());
		// Postgres redondea actualizado_en a microsegundos: releer la fila para devolver la versión que un próximo
		// PUT va a comparar, no la del reloj de la JVM (mismo motivo que en EntornoExternoService).
		entityManager.refresh(m);
		return responder(m);
	}

	/**
	 * Sobre qué monto se calcula la materialidad de desempeño: la global **ya redondeada** si el auditor la redondeó,
	 * y si no, la calculada.
	 *
	 * <p>Hasta el 2026-09-23 era siempre la redondeada, y eso dejaba afuera un caso real: la práctica de BEBA de la
	 * cátedra **no redondea nada** y saca el desempeño del valor con todos sus decimales
	 * (1.965.925,82162852 × 75 % = 1.474.444,37). Con la regla vieja, esa fila se guardaba con el desempeño en
	 * {@code null} sin decir por qué. El caso MACOFI, que sí redondea (15.000 × 75 % = 11.250), sigue dando lo
	 * mismo que antes: cuando hay redondeo, manda el redondeo.
	 */
	private static BigDecimal baseDeDesempeno(MaterialidadRequest request, BigDecimal valorCalculado) {
		return request.valorRedondeado() != null ? request.valorRedondeado() : valorCalculado;
	}

	/**
	 * Un % elegido tiene que caer dentro del rango elegido para él (2026-09-22 para el % seleccionado y su rango PIE;
	 * 2026-09-23 para el % de desempeño y su rango). Los porcentajes van en fracción (0,05 = 5 %) y los rangos en
	 * puntos porcentuales (3,00 = 3 %), así que se pasa a puntos antes de comparar. Los bordes cuentan como dentro. Sin
	 * los tres valores no hay nada que comparar, y con el rango invertido tampoco: ese caso es otro error y no se
	 * inventa uno acá.
	 *
	 * <p>El rango **no es obligatorio** para el API: hay filas guardadas con % de desempeño y sin rango, y rechazarlas
	 * al volver a guardarlas por una regla que no existía cuando se escribieron sería un cambio de contrato. Que se
	 * elija primero lo exige la pantalla.
	 */
	private static void validarDentroDelRango(
			String campo, String nombre, String nombreRango, BigDecimal fraccion, BigDecimal min, BigDecimal max) {
		if (min == null || max == null || fraccion == null || max.compareTo(min) < 0) {
			return;
		}
		BigDecimal puntos = fraccion.multiply(BigDecimal.valueOf(100));
		if (puntos.compareTo(min) >= 0 && puntos.compareTo(max) <= 0) {
			return;
		}
		throw new CampoInvalidoException(
				campo,
				"El %s (%s %%) tiene que estar dentro del %s (%s %% – %s %%)."
						.formatted(nombre, comoPorcentaje(puntos), nombreRango, comoPorcentaje(min), comoPorcentaje(max)));
	}

	private static String comoPorcentaje(BigDecimal valor) {
		return valor.stripTrailingZeros().toPlainString().replace('.', ',');
	}

	private static BigDecimal multiplicar(BigDecimal base, BigDecimal factor) {
		if (base == null || factor == null) {
			return null;
		}
		return base.multiply(factor).setScale(2, RoundingMode.HALF_UP);
	}

	private static BigDecimal multiplicarPorcentajePuntos(BigDecimal base, BigDecimal puntosPorcentuales) {
		if (base == null || puntosPorcentuales == null) {
			return null;
		}
		return multiplicar(base, puntosPorcentuales.divide(BigDecimal.valueOf(100)));
	}

	/**
	 * Reemplazo completo de la lista de cuentas con materialidad específica, igual que los competidores de 1.1:
	 * llega la lista entera y se rehace. {@code null} no es lo mismo que lista vacía — {@code null} es "no me
	 * ocupo de esto" y deja lo que había, para que un cliente viejo que no manda el campo no borre las cuentas
	 * de nadie.
	 */
	private void guardarEspecificas(Long materialidadId, List<MaterialidadEspecificaDto> especificas) {
		if (especificas == null) {
			return;
		}
		especificaRepository.deleteByMaterialidadId(materialidadId);
		especificaRepository.saveAll(especificas.stream()
				.map(e -> new MaterialidadEspecifica(
						materialidadId, e.cuenta(), e.saldo(), e.orden(), e.resultadoNormalizado()))
				.toList());
	}

	/**
	 * La materialidad específica de una cuenta: {@code materialidad de desempeño x raiz(saldo / base)}.
	 *
	 * <p>Sale de los dos casos de la cátedra, que la calculan igual con bases distintas: BEBA con los ingresos
	 * (1.474.444,37 × √(10.255.048,79 / 98.296.291,08) = 476.243,09) y MACOFI con el total del activo
	 * (11.300 × √(1.096.481 / 2.238.364) = 7.908,86). Las cuatro filas del ejemplo de BEBA dan exacto.
	 *
	 * <p>La materialidad de desempeño es la <b>redondeada si la hay</b>, y si no la calculada: la misma regla
	 * que {@code baseDeDesempeno}, porque BEBA no redondea y MACOFI sí.
	 *
	 * <p>Devuelve {@code null} si falta el desempeño o la base, o si la base no es positiva: sin denominador no
	 * hay raíz que sacar, y un cero ahí no es un resultado sino un dato que falta.
	 */
	private static BigDecimal materialidadEspecifica(Materialidad m, BigDecimal saldo) {
		BigDecimal desempeno = m.getValorDesempenoRedondeado() != null
				? m.getValorDesempenoRedondeado()
				: m.getValorDesempenoCalculado();
		BigDecimal base = m.getBaseMaterialidadEspecifica();
		if (desempeno == null || base == null || base.signum() <= 0 || saldo == null || saldo.signum() < 0) {
			return null;
		}
		double proporcion = saldo.doubleValue() / base.doubleValue();
		return desempeno.multiply(BigDecimal.valueOf(Math.sqrt(proporcion))).setScale(2, RoundingMode.HALF_UP);
	}

	private MaterialidadResponse responder(Materialidad m) {
		List<MaterialidadEspecificaDto> especificas =
				especificaRepository.findByMaterialidadIdOrderByOrden(m.getId()).stream()
						.map(e -> new MaterialidadEspecificaDto(
								e.getCuenta(),
								e.getSaldo(),
								e.getOrden(),
								e.getResultadoNormalizado(),
								materialidadEspecifica(m, e.getSaldo())))
						.toList();
		return new MaterialidadResponse(
				m.isEmpresaPie(),
				m.getPuntoReferencia(),
				m.getValorBase(),
				m.getRangoPieMin(),
				m.getRangoPieMax(),
				m.getPorcentajeSeleccionado(),
				m.getMaterialidadCriterioMin(),
				m.getMaterialidadCriterioMax(),
				m.getValorCalculado(),
				m.getValorRedondeado(),
				m.getBaseMaterialidadEspecifica(),
				especificas,
				m.getRangoDesempenoMin(),
				m.getRangoDesempenoMax(),
				m.getPorcentajeDesempeno(),
				m.getValorDesempenoCalculado(),
				m.getValorDesempenoRedondeado(),
				m.getResultadoNormalizado(),
				m.getResultadoNormalizadoDesempeno(),
				m.getJustificacion(),
				m.getPorcentajeInsignificante(),
				m.getValorInsignificante(),
				m.getActualizadoEn());
	}
}
