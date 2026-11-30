package bo.edu.ucb.saducb.shared.ia;

import java.util.List;

/**
 * Lo que devolvió {@code POST /ia/sugerir-preguntas-control}, todavía enmascarado. Mismos campos de registro que
 * {@link RespuestaSugerenciasRiesgo}.
 */
public record RespuestaSugerenciasPreguntaControl(
		List<Sugerencia> sugerencias,
		List<String> normasConsultadas,
		RespaldoNormativo respaldo,
		String modelo,
		String promptUsado,
		String respuestaModelo) {

	/**
	 * @param pregunta cerrada, entre signos de interrogación; «Sí» es la respuesta favorable
	 * @param fuente la norma o el documento del fragmento que la inspiró; null si no citó uno entregado
	 */
	public record Sugerencia(String pregunta, String fuente, String justificacion) {
	}
}
