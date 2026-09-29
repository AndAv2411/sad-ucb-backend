package bo.edu.ucb.saducb.modules.muestreo.service;

import bo.edu.ucb.saducb.modules.muestreo.dto.CandidatoRevisionDto;
import bo.edu.ucb.saducb.modules.muestreo.entity.PoblacionElemento;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Las partidas de la población que conviene mirar antes de sortear, encontradas con <b>aritmética</b>.
 *
 * <p>Esto ocupa el lugar que el diseño original le daba a la IA en la sub-fase 4.2 ("candidatos a partidas
 * específicas"). Se separó a propósito (2026-09-24): <b>la mayor parte de ese trabajo no necesita un
 * modelo</b>. Comparar saldos contra un umbral, encontrar códigos repetidos o detectar un importe sin
 * centavos son cuentas, y como cuentas son exactas, reproducibles y gratis — no dependen de que exista el
 * servicio de IA ni de que alguien pague una API.
 *
 * <p><b>Ninguna regla inventa un umbral.</b> Es la objeción que el usuario hizo dos veces sobre otros
 * números del sistema, y vale igual acá:
 *
 * <ul>
 *   <li>Las dos reglas con umbral lo toman <b>del propio modelo</b>: el intervalo de muestreo y la
 *       materialidad de ejecución, que ya están calculados. Si falta el cuestionario, esas dos reglas
 *       simplemente no se aplican, en vez de recurrir a un número de reemplazo.
 *   <li>Las otras cuatro no tienen umbral: un saldo negativo es negativo, un código repetido está
 *       repetido.
 * </ul>
 *
 * <p><b>Señala, no marca.</b> Marcar una partida como específica sigue siendo una acción deliberada del
 * auditor. Y no toca {@code candidato_ia}, que es de la IA: son dos cosas distintas y el diseño pide
 * explícitamente no fusionarlas.
 */
public final class RevisionAritmeticaPoblacion {

	/** Un saldo mayor o igual al intervalo entra a la muestra con certeza, no por azar. */
	static final String MOTIVO_INTERVALO = "Su saldo supera el intervalo de muestreo: entraría a la muestra igual";

	/** Una sola partida por encima del error tolerable puede ser material por sí misma. */
	static final String MOTIVO_MATERIALIDAD = "Su saldo supera la materialidad de ejecución";

	static final String MOTIVO_NEGATIVO = "Saldo negativo";
	static final String MOTIVO_CERO = "Saldo en cero";
	static final String MOTIVO_DUPLICADO = "El código se repite en la población";
	/**
	 * <b>Ya no se usa como motivo por elemento</b> (2026-09-24). Se probó contra la planilla real de la
	 * cátedra y marcaba <b>93 de 462</b> filas — el 20 % de los saldos de esa cartera no tiene centavos—,
	 * ahogando a los 11 candidatos que de verdad había. Un detector que señala una de cada cinco filas no
	 * señala nada.
	 *
	 * <p>La intuición contable seguía siendo válida —un importe redondo entre importes precisos huele a
	 * estimación—, pero solo dice algo cuando los redondos son <b>raros</b>, y acá no lo son. Así que el
	 * dato pasó a ser un <b>recuento agregado</b> en la respuesta: la información queda, sin ruido.
	 */
	static final String MOTIVO_REDONDO_RETIRADO = "Importe sin centavos";

	private RevisionAritmeticaPoblacion() {
	}

	/**
	 * @param intervalo del cálculo del muestreo; {@code null} si el cuestionario está incompleto.
	 * @param materialidadEjecucion lo que contestó el auditor; {@code null} si todavía no la cargó.
	 */
	public static List<CandidatoRevisionDto> revisar(
			List<PoblacionElemento> elementos, BigDecimal intervalo, BigDecimal materialidadEjecucion) {
		Map<String, Long> vecesPorCodigo = elementos.stream()
				.map(PoblacionElemento::getCodigo)
				.filter(c -> c != null && !c.isBlank())
				.collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));

		List<CandidatoRevisionDto> candidatos = new ArrayList<>();
		for (PoblacionElemento e : elementos) {
			List<String> motivos = motivosDe(e, intervalo, materialidadEjecucion, vecesPorCodigo);
			if (!motivos.isEmpty()) {
				candidatos.add(new CandidatoRevisionDto(
						e.getId(), e.getNumeroFila(), e.getCodigo(), e.getCliente(), e.getSaldo(),
						e.isSeleccionado(), motivos));
			}
		}
		// De mayor a menor saldo: lo que más dinero pone en juego se mira primero. Los nulos al final.
		candidatos.sort((a, b) -> comparar(b.saldo(), a.saldo()));
		return candidatos;
	}

	private static List<String> motivosDe(
			PoblacionElemento e,
			BigDecimal intervalo,
			BigDecimal materialidadEjecucion,
			Map<String, Long> vecesPorCodigo) {
		List<String> motivos = new ArrayList<>();
		BigDecimal saldo = e.getSaldo();

		if (saldo != null) {
			if (saldo.signum() < 0) {
				motivos.add(MOTIVO_NEGATIVO);
			} else if (saldo.signum() == 0) {
				motivos.add(MOTIVO_CERO);
			} else {
				// Solo para saldos deudores: el MUM muestrea unidades monetarias positivas.
				if (intervalo != null && intervalo.signum() > 0 && saldo.compareTo(intervalo) >= 0) {
					motivos.add(MOTIVO_INTERVALO);
				}
				if (materialidadEjecucion != null
						&& materialidadEjecucion.signum() > 0
						&& saldo.compareTo(materialidadEjecucion) >= 0) {
					motivos.add(MOTIVO_MATERIALIDAD);
				}
			}
		}

		String codigo = e.getCodigo();
		if (codigo != null && !codigo.isBlank() && vecesPorCodigo.getOrDefault(codigo, 0L) > 1) {
			motivos.add(MOTIVO_DUPLICADO);
		}
		return motivos;
	}

	/**
	 * Cuántos saldos deudores vienen sin centavos.
	 *
	 * <p>Es una <b>observación agregada</b>, no un motivo por elemento: ver {@link #MOTIVO_REDONDO_RETIRADO}.
	 * Un número alto puede querer decir que buena parte de la cartera son estimaciones o asientos manuales, y
	 * eso es algo que el auditor mira una vez sobre el total, no fila por fila.
	 */
	public static int contarImportesSinCentavos(List<PoblacionElemento> elementos) {
		return (int) elementos.stream()
				.filter(e -> e.getSaldo() != null && e.getSaldo().signum() > 0 && sinCentavos(e.getSaldo()))
				.count();
	}

	private static boolean sinCentavos(BigDecimal saldo) {
		return saldo.stripTrailingZeros().scale() <= 0;
	}

	private static int comparar(BigDecimal a, BigDecimal b) {
		if (a == null) {
			return b == null ? 0 : 1;
		}
		return b == null ? -1 : a.compareTo(b);
	}

	/** Un resumen en una línea, para el registro de la sub-fase. */
	public static String resumen(List<CandidatoRevisionDto> candidatos, int revisados) {
		return String.format(
				Locale.ROOT, "%d de %d elementos para revisar", candidatos.size(), revisados);
	}
}
