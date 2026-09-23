package bo.edu.ucb.saducb.modules.muestreo.dto;

import bo.edu.ucb.saducb.modules.muestreo.service.ModeloMuestreoMum;
import java.math.BigDecimal;

/**
 * Como sale el tamano de la muestra, paso por paso. Es lo que antes el auditor tenia que tener en la cabeza (o en
 * una tabla impresa) y por eso terminaba tecleando un factor suelto: aca se muestra cada eslabon.
 *
 * <p>Se calcula al vuelo, no se guarda: es funcion pura del cuestionario y de los saldos importados. Es
 * {@code null} mientras falte la materialidad de ejecucion o el riesgo.
 *
 * @param riesgoAceptacionIncorrecta en tanto por uno: 0,0500 es un 5 %.
 * @param factorExpansion {@code null} si no se espera ninguna incorreccion, que es el caso habitual: ese factor
 *     solo existe para ampliar la incorreccion esperada, y mostrarlo cuando no hay ninguna es una linea de mas en
 *     la pantalla que no explica nada.
 * @param incorreccionEsperadaAjustada la incorreccion esperada ya ampliada. {@code null} por el mismo motivo.
 * @param tamanoMuestra unidades monetarias a seleccionar; las filas pueden ser menos (ver la ejecucion).
 */
public record CalculoMuestreoDto(
		BigDecimal riesgoAceptacionIncorrecta,
		BigDecimal factorConfiabilidad,
		BigDecimal factorExpansion,
		BigDecimal incorreccionEsperadaAjustada,
		BigDecimal intervalo,
		int tamanoMuestra) {

	public static CalculoMuestreoDto desde(ModeloMuestreoMum.Calculo c) {
		boolean esperaIncorrecciones = c.incorreccionEsperadaAjustada().signum() > 0;
		return new CalculoMuestreoDto(
				c.riesgoAceptacionIncorrecta(),
				c.factorConfiabilidad(),
				esperaIncorrecciones ? c.factorExpansion() : null,
				esperaIncorrecciones ? c.incorreccionEsperadaAjustada() : null,
				c.intervalo(),
				c.tamanoMuestra());
	}
}
