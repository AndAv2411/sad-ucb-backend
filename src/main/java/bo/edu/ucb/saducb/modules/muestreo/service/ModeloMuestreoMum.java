package bo.edu.ucb.saducb.modules.muestreo.service;

import bo.edu.ucb.saducb.common.exception.MuestreoConfiguracionInvalidaException;
import bo.edu.ucb.saducb.modules.muestreo.entity.RiesgoIncorreccionMaterial;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * El muestreo por unidades monetarias (MUM) de la NIA 530, aplicado al cuestionario de la sub-fase 4.2.
 *
 * <p>Reemplaza (2026-09-22) al viejo {@code FactorConfianza}, donde el auditor <b>tecleaba</b> el factor —"95% -
 * 3.0"— copiándolo de una tabla impresa. La NIA 530 pide considerar el riesgo de muestreo al determinar el tamaño de
 * la muestra, y su Apéndice 3 lo dice explícito: cuanto menor el riesgo que el auditor está dispuesto a aceptar,
 * mayor la muestra. Ese riesgo no es un número suelto: sale del modelo de riesgo de auditoría de la NIA 200, con la
 * valoración que el auditor ya hizo en 4.3. Así que acá no se teclea nada: se deriva.
 *
 * <pre>
 * riesgo de incorrección material (4.3)  ─┐
 * otros procedimientos sustantivos       ─┴─&gt; riesgo de aceptación incorrecta (RAI)
 * RAI                                    ───&gt; factor de confiabilidad  (Poisson, cero incorrecciones)
 * RAI                                    ───&gt; factor de expansión      (solo si se espera incorrección)
 * materialidad de ejecución, incorrección esperada, valor de la población ───&gt; intervalo y tamaño
 * </pre>
 *
 * <h2>1. Riesgo de aceptación incorrecta</h2>
 *
 * <p>Es el modelo de riesgo de auditoría despejado: {@code RAI = RA / (RIM x ROPS)}.
 *
 * <ul>
 *   <li><b>RA = 5 %</b>: el riesgo de auditoría global que se acepta. Es la constante de la profesión (un 95 % de
 *       confianza en la opinión); la NIA 200 pide reducirlo a un nivel aceptablemente bajo, sin fijar el número.
 *   <li><b>RIM</b>: el riesgo de incorrección material valorado en 4.3 — alto 100 %, moderado 60 %, bajo 30 %. Ya
 *       incluye el riesgo de control, por eso <b>no</b> hay una pregunta aparte de "reducción por pruebas de
 *       controles": preguntarlo dos veces contaba dos veces el mismo alivio, y era la mitad de la confusión del
 *       cuestionario viejo.
 *   <li><b>ROPS</b>: el riesgo de que <i>otros</i> procedimientos sustantivos sobre la misma afirmación —una revisión
 *       analítica, típicamente— no detecten la incorrección. Sin esos procedimientos es 100 %: el muestreo carga solo
 *       con toda la evidencia. Con ellos, 50 %.
 * </ul>
 *
 * <h2>2. Factor de confiabilidad</h2>
 *
 * <p>{@code -ln(RAI)}, redondeado hacia arriba a dos decimales: es el percentil de la Poisson con cero incorrecciones
 * esperadas, la misma tabla que publica la guía de muestreo del AICPA y que los auditores copian a mano. El redondeo
 * hacia arriba no es un detalle: reproduce exactamente los valores publicados (1 % → 4,61; 5 % → 3,00; 10 % → 2,31;
 * 50 % → 0,70; truncando darían 4,60, 2,99 y 2,30) y siempre peca de muestra grande, nunca de chica.
 *
 * <h2>3. Factor de expansión</h2>
 *
 * <p>La incorrección esperada no entra cruda en la fórmula: la guía del AICPA la amplía por un factor tabulado, que
 * cubre el riesgo de que la incorrección real supere a la esperada. No tiene forma cerrada —es una tabla empírica—,
 * así que va escrita entera. Para un RAI intermedio se toma el tramo inmediatamente inferior, que es el factor más
 * grande de los dos: ante la duda, muestra más grande. Con incorrección esperada cero, el factor no se usa.
 *
 * <h2>4. Intervalo y tamaño</h2>
 *
 * <pre>
 * intervalo = (materialidad de ejecución - incorrección esperada x factor de expansión) / factor de confiabilidad
 * tamaño    = techo(valor de la población sujeta a muestreo / intervalo)
 * </pre>
 *
 * <p>Con incorrección esperada cero queda {@code intervalo = materialidad de ejecución / factor}, que es la fórmula
 * que el módulo ya usaba: lo de ahora la generaliza, no la contradice. El <b>valor de la población sujeta a
 * muestreo</b> es la suma de los saldos positivos que no son partida específica: las partidas específicas se examinan
 * al 100 % y salen de la población muestreada (seleccionar partidas específicas no es muestreo, NIA 500, y sus
 * resultados no se proyectan), y los saldos negativos o en cero se revisan aparte.
 */
public final class ModeloMuestreoMum {

	/** Riesgo de auditoría aceptado. El 5 % de siempre. */
	private static final BigDecimal RIESGO_AUDITORIA = new BigDecimal("0.05");

	/** Riesgo de que otros procedimientos sustantivos no detecten la incorrección: sin ellos 100 %, con ellos 50 %. */
	private static final BigDecimal SIN_OTROS_PROCEDIMIENTOS = BigDecimal.ONE;

	private static final BigDecimal CON_OTROS_PROCEDIMIENTOS = new BigDecimal("0.50");

	/** Factores de expansión de la guía de muestreo del AICPA, por riesgo de aceptación incorrecta. */
	private static final NavigableMap<BigDecimal, BigDecimal> FACTOR_EXPANSION = new TreeMap<>();

	static {
		FACTOR_EXPANSION.put(new BigDecimal("0.01"), new BigDecimal("1.90"));
		FACTOR_EXPANSION.put(new BigDecimal("0.05"), new BigDecimal("1.60"));
		FACTOR_EXPANSION.put(new BigDecimal("0.10"), new BigDecimal("1.50"));
		FACTOR_EXPANSION.put(new BigDecimal("0.15"), new BigDecimal("1.40"));
		FACTOR_EXPANSION.put(new BigDecimal("0.20"), new BigDecimal("1.30"));
		FACTOR_EXPANSION.put(new BigDecimal("0.25"), new BigDecimal("1.25"));
		FACTOR_EXPANSION.put(new BigDecimal("0.30"), new BigDecimal("1.20"));
		FACTOR_EXPANSION.put(new BigDecimal("0.37"), new BigDecimal("1.15"));
		FACTOR_EXPANSION.put(new BigDecimal("0.50"), new BigDecimal("1.00"));
	}

	private ModeloMuestreoMum() {
	}

	/**
	 * Lo que el sistema deriva del cuestionario. Nada de esto se guarda: es función pura de la configuración, y un
	 * derivado guardado es un derivado que algún día queda desincronizado (mismo criterio que la V19 con el riesgo de
	 * incorrección material). Lo único que se persiste es lo que fija una corrida concreta —intervalo, tamaño,
	 * arranque aleatorio—, porque esa muestra ya se ejecutó y tiene que poder reconstruirse.
	 *
	 * @param incorreccionEsperadaAjustada la incorrección esperada multiplicada por el factor de expansión.
	 * @param tamanoMuestra unidades monetarias a seleccionar. Los elementos que finalmente entran a la muestra pueden
	 *     ser menos: un saldo mayor al intervalo cubre varias posiciones y se cuenta una sola vez.
	 */
	public record Calculo(
			BigDecimal riesgoAceptacionIncorrecta,
			BigDecimal factorConfiabilidad,
			BigDecimal factorExpansion,
			BigDecimal incorreccionEsperadaAjustada,
			BigDecimal intervalo,
			int tamanoMuestra) {
	}

	/** RAI = RA / (RIM x ROPS). Ver el apartado 1. */
	public static BigDecimal riesgoAceptacionIncorrecta(
			RiesgoIncorreccionMaterial riesgoIncorreccionMaterial, boolean otrosProcedimientosSustantivos) {
		BigDecimal rim = switch (riesgoIncorreccionMaterial) {
			case ALTO -> BigDecimal.ONE;
			case MODERADO -> new BigDecimal("0.60");
			case BAJO -> new BigDecimal("0.30");
		};
		BigDecimal rops = otrosProcedimientosSustantivos ? CON_OTROS_PROCEDIMIENTOS : SIN_OTROS_PROCEDIMIENTOS;
		return RIESGO_AUDITORIA.divide(rim.multiply(rops), 4, RoundingMode.HALF_UP);
	}

	/** {@code -ln(RAI)} redondeado hacia arriba a dos decimales. Ver el apartado 2. */
	public static BigDecimal factorConfiabilidad(BigDecimal riesgoAceptacionIncorrecta) {
		double factor = -Math.log(riesgoAceptacionIncorrecta.doubleValue());
		return BigDecimal.valueOf(factor).setScale(2, RoundingMode.CEILING);
	}

	/** El factor de expansión del tramo inmediatamente inferior de la tabla. Ver el apartado 3. */
	public static BigDecimal factorExpansion(BigDecimal riesgoAceptacionIncorrecta) {
		var tramo = FACTOR_EXPANSION.floorEntry(riesgoAceptacionIncorrecta);
		return tramo == null ? FACTOR_EXPANSION.firstEntry().getValue() : tramo.getValue();
	}

	/**
	 * El cálculo completo del apartado 4.
	 *
	 * @param valorPoblacionSujetaAMuestreo suma de los saldos positivos que no son partida específica.
	 * @throws MuestreoConfiguracionInvalidaException si la incorrección esperada ampliada se come la materialidad de
	 *     ejecución: ahí no hay muestra que alcance, y dividir igual daría un intervalo negativo.
	 */
	public static Calculo calcular(
			BigDecimal valorPoblacionSujetaAMuestreo,
			BigDecimal materialidadEjecucion,
			BigDecimal incorreccionEsperada,
			RiesgoIncorreccionMaterial riesgoIncorreccionMaterial,
			boolean otrosProcedimientosSustantivos) {
		BigDecimal rai = riesgoAceptacionIncorrecta(riesgoIncorreccionMaterial, otrosProcedimientosSustantivos);
		BigDecimal factorConfiabilidad = factorConfiabilidad(rai);
		BigDecimal factorExpansion = factorExpansion(rai);
		BigDecimal esperada = incorreccionEsperada == null ? BigDecimal.ZERO : incorreccionEsperada;
		BigDecimal esperadaAjustada = esperada.multiply(factorExpansion).setScale(2, RoundingMode.HALF_UP);

		BigDecimal margen = materialidadEjecucion.subtract(esperadaAjustada);
		if (margen.signum() <= 0) {
			throw new MuestreoConfiguracionInvalidaException(
					("La incorrección esperada, ampliada por el factor de expansión %s, llega a %s y no deja margen bajo la "
							+ "materialidad de ejecución %s. Con esa expectativa el muestreo no puede dar seguridad: revise la "
							+ "incorrección esperada o extienda el procedimiento a un examen del 100 %%.")
									.formatted(
											factorExpansion.toPlainString(),
											esperadaAjustada.toPlainString(),
											materialidadEjecucion.toPlainString()));
		}

		BigDecimal intervalo = margen.divide(factorConfiabilidad, 2, RoundingMode.HALF_UP);
		if (intervalo.signum() <= 0) {
			throw new MuestreoConfiguracionInvalidaException("El intervalo de muestreo calculado debe ser mayor a cero.");
		}
		int tamano = valorPoblacionSujetaAMuestreo.signum() <= 0
				? 0
				: valorPoblacionSujetaAMuestreo
						.divide(intervalo, MathContext.DECIMAL64)
						.setScale(0, RoundingMode.CEILING)
						.intValueExact();

		return new Calculo(rai, factorConfiabilidad, factorExpansion, esperadaAjustada, intervalo, tamano);
	}
}
