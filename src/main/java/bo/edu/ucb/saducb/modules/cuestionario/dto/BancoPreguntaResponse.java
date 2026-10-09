package bo.edu.ucb.saducb.modules.cuestionario.dto;

import bo.edu.ucb.saducb.modules.cuestionario.entity.BancoPregunta;
import java.time.OffsetDateTime;

/** Una pregunta del banco. {@code version} va en el próximo PUT. */
public record BancoPreguntaResponse(Long id, String categoria, String texto, OffsetDateTime creadoEn, OffsetDateTime version) {

	public static BancoPreguntaResponse desde(BancoPregunta p) {
		return new BancoPreguntaResponse(p.getId(), p.getCategoria(), p.getTexto(), p.getCreadoEn(), p.getActualizadoEn());
	}
}
