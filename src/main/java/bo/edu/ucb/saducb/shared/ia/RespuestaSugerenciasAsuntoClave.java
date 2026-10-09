package bo.edu.ucb.saducb.shared.ia;

import java.util.List;

/**
 * Lo que devolvió {@code POST /ia/sugerir-asuntos-clave}, todavía enmascarado. Mismos campos de registro que
 * {@link RespuestaSugerenciasRiesgo}.
 */
public record RespuestaSugerenciasAsuntoClave(
		List<Sugerencia> sugerencias,
		List<String> normasConsultadas,
		RespaldoNormativo respaldo,
		String modelo,
		String promptUsado,
		String respuestaModelo) {

	/**
	 * @param criterioNormativo null si nombraba una norma que no estaba en los fragmentos (lo valida el servicio)
	 * @param fuente la norma o el documento del fragmento que la respalda; null si no citó uno entregado
	 */
	public record Sugerencia(
			String titulo,
			String practicaEmpresa,
			String criterioNormativo,
			String respuestaAuditor,
			String fuente,
			String justificacion) {
	}
}
