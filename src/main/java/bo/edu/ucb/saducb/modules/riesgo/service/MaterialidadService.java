package bo.edu.ucb.saducb.modules.riesgo.service;

import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.modules.riesgo.dto.MaterialidadRequest;
import bo.edu.ucb.saducb.modules.riesgo.dto.MaterialidadResponse;
import bo.edu.ucb.saducb.modules.riesgo.entity.Materialidad;
import bo.edu.ucb.saducb.modules.riesgo.repository.MaterialidadRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MaterialidadService {

	private final MaterialidadRepository materialidadRepository;
	private final FaseService faseService;

	@PersistenceContext
	private EntityManager entityManager;

	public MaterialidadService(MaterialidadRepository materialidadRepository, FaseService faseService) {
		this.materialidadRepository = materialidadRepository;
		this.faseService = faseService;
	}

	@Transactional(readOnly = true)
	public MaterialidadResponse obtener(Long faseId) {
		return materialidadRepository.findByFaseId(faseId).map(MaterialidadService::responder).orElseGet(MaterialidadResponse::vacio);
	}

	@Transactional
	public MaterialidadResponse actualizar(Long faseId, MaterialidadRequest request) {
		faseService.validarNoAprobada(faseId);
		validarDentroDelRango(
				"porcentajeSeleccionado", "% seleccionado", "rango PIE",
				request.porcentajeSeleccionado(), request.rangoPieMin(), request.rangoPieMax());
		validarDentroDelRango(
				"porcentajeDesempeno", "% de desempeño", "rango de desempeño",
				request.porcentajeDesempeno(), request.rangoDesempenoMin(), request.rangoDesempenoMax());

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
		m.setRangoDesempenoMin(request.rangoDesempenoMin());
		m.setRangoDesempenoMax(request.rangoDesempenoMax());
		m.setPorcentajeDesempeno(request.porcentajeDesempeno());
		m.setValorDesempenoRedondeado(request.valorDesempenoRedondeado());

		// porcentajeSeleccionado/porcentajeDesempeno son fracciones (0.05 = 5%), pero rangoPieMin/Max
		// están en puntos porcentuales (3.00 = 3%) tal cual aparecen en el Excel de referencia — por
		// eso el rango se divide entre 100 antes de multiplicar, y el porcentaje seleccionado no.
		m.setValorCalculado(multiplicar(request.valorBase(), request.porcentajeSeleccionado()));
		m.setMaterialidadCriterioMin(multiplicarPorcentajePuntos(request.valorBase(), request.rangoPieMin()));
		m.setMaterialidadCriterioMax(multiplicarPorcentajePuntos(request.valorBase(), request.rangoPieMax()));
		// La base del paso 2 es la materialidad global YA REDONDEADA (criterio del auditor),
		// no el valor calculado sin redondear.
		m.setValorDesempenoCalculado(multiplicar(request.valorRedondeado(), request.porcentajeDesempeno()));

		m = materialidadRepository.saveAndFlush(m);
		// Postgres redondea actualizado_en a microsegundos: releer la fila para devolver la versión que un próximo
		// PUT va a comparar, no la del reloj de la JVM (mismo motivo que en EntornoExternoService).
		entityManager.refresh(m);
		return responder(m);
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

	private static MaterialidadResponse responder(Materialidad m) {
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
				m.getRangoDesempenoMin(),
				m.getRangoDesempenoMax(),
				m.getPorcentajeDesempeno(),
				m.getValorDesempenoCalculado(),
				m.getValorDesempenoRedondeado(),
				m.getActualizadoEn());
	}
}
