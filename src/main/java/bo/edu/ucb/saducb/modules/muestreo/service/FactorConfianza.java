package bo.edu.ucb.saducb.modules.muestreo.service;

import bo.edu.ucb.saducb.common.exception.MuestreoConfiguracionInvalidaException;
import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * El factor de confianza del muestreo por unidad monetaria, leído del texto que escribió el auditor (2026-09-22).
 *
 * <p>Se guarda como texto ({@code muestreo.factor_confianza VARCHAR(20)}) porque el auditor a veces anota junto al
 * número el nivel de confianza: "2,31 (90 %)". Hasta esta fecha el cálculo hacía {@code new BigDecimal(texto)}, así
 * que eso, o un simple "3,0" con coma decimal, recién fallaba al ejecutar. Ahora se toma **el número del comienzo**,
 * con coma o punto decimal.
 *
 * <p>Y se rechaza lo que es claramente el **porcentaje** en vez del factor: 95 o 0,95 en lugar de 3. Los factores de
 * confiabilidad del MUM (con cero errores esperados) van de 1,0 (63 %) a 4,61 (99 %), y el rango aceptado es 1–10.
 * Sin este control, 95 daba un intervalo 30 veces más chico y una muestra absurda, y 0,95 una muestra tres veces más
 * chica que la de 3, sin ningún error.
 *
 * <p>El mínimo en 1 deja afuera el 0,7 (50 % de confianza), un factor poco usado; a cambio atrapa el 0,95, que es la
 * confusión más probable. Si algún día hace falta, se baja acá.
 */
public final class FactorConfianza {

	private static final Pattern NUMERO_INICIAL = Pattern.compile("^\\s*(\\d+(?:[.,]\\d+)?)");
	private static final BigDecimal MINIMO = BigDecimal.ONE;
	private static final BigDecimal MAXIMO = BigDecimal.TEN;

	private FactorConfianza() {}

	public static BigDecimal interpretar(String texto) {
		Matcher m = NUMERO_INICIAL.matcher(texto == null ? "" : texto);
		if (!m.find()) {
			throw new MuestreoConfiguracionInvalidaException(
					"El factor de confianza '%s' no empieza con un número (por ejemplo, 3 para un 95 %% de confianza)."
							.formatted(texto));
		}
		BigDecimal factor = new BigDecimal(m.group(1).replace(',', '.'));
		if (factor.compareTo(MINIMO) < 0 || factor.compareTo(MAXIMO) > 0) {
			throw new MuestreoConfiguracionInvalidaException(
					("El factor de confianza %s no es razonable: es el factor, no el porcentaje. Para un 95 %% de confianza "
							+ "es 3; para 90 %%, 2,31; para 99 %%, 4,61.").formatted(m.group(1)));
		}
		return factor;
	}
}
