package bo.edu.ucb.saducb.shared.ia;

import java.util.List;
import java.util.Map;

/**
 * Lo que se le manda al servicio de IA en {@code POST /ia/sugerir-procedimientos} (punto 2 del candado, 5.3). Como en
 * {@link SolicitudSugerenciasRiesgo}, todo el texto va <b>ya enmascarado</b>.
 *
 * @param riesgos los riesgos de 4.3 para los que se piden procedimientos, ya elegidos y en orden de prioridad
 * @param procedimientosExistentes los que el programa ya tiene, para no repetirlos
 * @param porRiesgo cuántos procedimientos como máximo para cada riesgo
 * @param contexto el mismo de {@link SolicitudSugerenciasRiesgo}, más el muestreo de 4.2
 */
public record SolicitudSugerenciasProcedimiento(
		long proyectoId,
		List<Riesgo> riesgos,
		List<String> procedimientosExistentes,
		int maximo,
		int porRiesgo,
		int topK,
		Map<String, Object> contexto,
		/** Documentos de la base que no se consultan: los limitados a otros usos (V60). */
		List<Long> excluirDocumentos) {

	/**
	 * @param nivel el riesgo de incorrección material o, si falta el de control, el inherente; null sin valorar
	 * @param deteccion el riesgo de detección aceptado en 4.3: bajo pide evidencia más persuasiva
	 * @param estrategia la estrategia de control que el equipo anotó para el riesgo
	 */
	public record Riesgo(
			long id,
			String descripcion,
			String categoria,
			String nivel,
			String deteccion,
			String estrategia,
			String comentarios) {
	}
}
