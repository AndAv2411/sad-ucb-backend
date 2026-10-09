package bo.edu.ucb.saducb.shared.ia;

import java.util.List;
import java.util.Map;

/**
 * Lo que se le manda al servicio de IA en {@code POST /ia/sugerir-asuntos-clave} (punto 3 del candado, 5.1, B7c). Como
 * en {@link SolicitudSugerenciasRiesgo}, todo el texto va <b>ya enmascarado</b>.
 *
 * @param perfilEntidad las mismas claves que en {@link SolicitudSugerenciasRiesgo}
 * @param riesgos los de 4.3, de mayor a menor puntuación; puede ser vacío
 * @param asuntosExistentes los títulos que la 5.1 ya tiene, para no repetirlos
 * @param contexto materialidad, alcance, hallazgos y observaciones (ver {@code ContextoDelProyecto})
 */
public record SolicitudSugerenciasAsuntoClave(
		long proyectoId,
		Map<String, String> perfilEntidad,
		List<Riesgo> riesgos,
		List<String> asuntosExistentes,
		int maximo,
		int topK,
		Map<String, Object> contexto,
		/** Documentos de la base que no se consultan: los limitados a otros usos (V60). */
		List<Long> excluirDocumentos) {

	/** @param nivel el de incorrección material o, si falta el control, el inherente; null sin valorar */
	public record Riesgo(String descripcion, String categoria, String nivel) {
	}
}
