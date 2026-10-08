package bo.edu.ucb.saducb.shared.ia;

import java.util.List;

/**
 * Lo que devolvió {@code POST /ia/sugerir-riesgos}, todavía enmascarado.
 *
 * @param normasConsultadas la referencia de cada fragmento recuperado, en orden de cercanía (puede repetirse)
 * @param promptUsado lo que vio el modelo de lenguaje, tal cual: va a {@code rag_consulta_log}
 * @param respuestaModelo lo que respondió el modelo antes de depurarlo, como JSON: también va al registro
 */
public record RespuestaSugerenciasRiesgo(
		List<Sugerencia> sugerencias,
		List<String> normasConsultadas,
		boolean contextoRecortado,
		/** Cuánto respaldo normativo tuvo la consulta (2026-10-08). */
		RespaldoNormativo respaldo,
		String modelo,
		String promptUsado,
		String respuestaModelo) {

	/** impacto y probabilidad pueden venir null: el servicio no inventa una valoración que el modelo no dio. */
	public record Sugerencia(
			String descripcion,
			String categoria,
			Short impacto,
			Short probabilidad,
			String referenciaNia,
			String justificacion,
			/** Por qué ese impacto y esa probabilidad (2026-10-01); puede venir null. */
			String justificacionNivel) {
	}
}
