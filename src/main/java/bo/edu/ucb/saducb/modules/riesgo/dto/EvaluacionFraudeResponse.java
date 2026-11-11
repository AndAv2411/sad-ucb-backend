package bo.edu.ucb.saducb.modules.riesgo.dto;

import bo.edu.ucb.saducb.modules.riesgo.entity.RespuestaFactor;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * La evaluación de los factores de riesgo de fraude de la 4.3 (V72), con el catálogo completo en su orden: cada factor
 * con su grupo, su texto y lo respondido ({@code null} si todavía no). {@code version} en null: nunca se guardó.
 */
public record EvaluacionFraudeResponse(List<Factor> factores, String conclusion, OffsetDateTime version) {

	public record Factor(
			String codigo,
			String grupo,
			String grupoNombre,
			String texto,
			RespuestaFactor respuesta,
			String observacion) {
	}
}
