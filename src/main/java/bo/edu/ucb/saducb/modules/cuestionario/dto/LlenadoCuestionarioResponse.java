package bo.edu.ucb.saducb.modules.cuestionario.dto;

import java.util.List;

/**
 * El llenado del cuestionario de la 3.1 (V62, P7): las respuestas y las observaciones guardadas. Las preguntas y las
 * secciones vienen de sus propios listados; la pantalla junta todo con {@code armarCuestionario}.
 */
public record LlenadoCuestionarioResponse(
		List<RespuestaCuestionarioResponse> respuestas, List<ObservacionCuestionarioResponse> observaciones) {
}
