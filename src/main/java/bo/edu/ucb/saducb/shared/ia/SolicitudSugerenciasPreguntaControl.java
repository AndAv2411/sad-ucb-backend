package bo.edu.ucb.saducb.shared.ia;

import java.util.List;
import java.util.Map;

/**
 * Lo que se le manda al servicio de IA en {@code POST /ia/sugerir-preguntas-control} (3.1, V74). Como en
 * {@link SolicitudSugerenciasRiesgo}, todo el texto va <b>ya enmascarado</b>.
 *
 * @param perfilEntidad las mismas claves que en {@link SolicitudSugerenciasRiesgo}
 * @param ciclo el nombre del ciclo del cuestionario; null: las preguntas son de la entidad en su conjunto
 * @param entendimiento la narrativa del proceso y la prueba de recorrido del ciclo (3.2, V70); null si no hay
 * @param preguntasExistentes las que ese destino ya tiene, en cualquier estado, para no repetirlas
 * @param contexto materialidad, alcance, hallazgos, observaciones, fraude (ver {@code ContextoDelProyecto})
 */
public record SolicitudSugerenciasPreguntaControl(
		long proyectoId,
		Map<String, String> perfilEntidad,
		String ciclo,
		String entendimiento,
		List<String> preguntasExistentes,
		int maximo,
		int topK,
		Map<String, Object> contexto,
		/** Documentos de la base que no se consultan: los limitados a otros usos (V60). */
		List<Long> excluirDocumentos) {
}
