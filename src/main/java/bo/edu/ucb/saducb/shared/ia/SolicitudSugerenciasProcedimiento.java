package bo.edu.ucb.saducb.shared.ia;

import java.util.List;

/**
 * Lo que se le manda al servicio de IA en {@code POST /ia/sugerir-procedimientos} (punto 2 del candado, 5.1). Como en
 * {@link SolicitudSugerenciasRiesgo}, todo el texto va <b>ya enmascarado</b>.
 *
 * @param riesgos los riesgos de 4.3 para los que se piden procedimientos, ya elegidos y en orden de prioridad
 * @param procedimientosExistentes los que el programa ya tiene, para no repetirlos
 * @param porRiesgo cuántos procedimientos como máximo para cada riesgo
 */
public record SolicitudSugerenciasProcedimiento(
		long proyectoId,
		List<Riesgo> riesgos,
		List<String> procedimientosExistentes,
		int maximo,
		int porRiesgo,
		int topK) {

	/** @param nivel el riesgo de incorrección material o, si falta el de control, el inherente; null sin valorar */
	public record Riesgo(long id, String descripcion, String categoria, String nivel) {
	}
}
