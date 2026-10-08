package bo.edu.ucb.saducb.shared.ia;

import java.util.List;

/**
 * Lo que devolvió {@code POST /ia/sugerir-procedimientos}, todavía enmascarado. Mismos campos de registro que
 * {@link RespuestaSugerenciasRiesgo}.
 */
public record RespuestaSugerenciasProcedimiento(
		List<Sugerencia> sugerencias,
		List<String> normasConsultadas,
		/** Cuánto respaldo normativo tuvo la consulta (2026-10-08). */
		RespaldoNormativo respaldo,
		String modelo,
		String promptUsado,
		String respuestaModelo) {

	/**
	 * @param riesgoId uno de los riesgos enviados: el servicio descarta lo que no responde a ninguno
	 * @param asercion el nombre de una de las {@code Asercion}, o null si el modelo no dio una válida
	 * @param cuenta la cuenta que examina, solo para un riesgo sin ciclo (V52); null si no la dio
	 */
	public record Sugerencia(
			long riesgoId,
			String procedimiento,
			String asercion,
			String cuenta,
			String referenciaNia,
			String justificacion) {
	}
}
