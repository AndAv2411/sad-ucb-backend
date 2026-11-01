package bo.edu.ucb.saducb.shared.ia;

import bo.edu.ucb.saducb.common.exception.LimiteConsultasIaException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Tope de consultas a la IA por proyecto (2026-10-30, acordado con la carrera), para que el gasto en el modelo de
 * lenguaje sea conocido de antemano ({@code sad-ucb.ia.consultas-por-proyecto}, 10 por omisión; 0, sin límite).
 *
 * <p>Se cuenta sobre {@code rag_consulta_log}, que tiene una fila por cada consulta que la IA respondió: una que falló
 * no gasta una consulta del proyecto. Se comprueba con la consulta ya tomada en {@link ConsultasIaEnCurso}; con varias
 * consultas simultáneas, dos sub-fases del mismo proyecto podrían pasar juntas la última, y eso se acepta.
 */
@Component
public class LimiteConsultasIa {

	private final RagConsultaLogRepository registro;
	private final int limite;

	public LimiteConsultasIa(
			RagConsultaLogRepository registro, @Value("${sad-ucb.ia.consultas-por-proyecto:10}") int limite) {
		this.registro = registro;
		this.limite = Math.max(0, limite);
	}

	/** Lanza {@link LimiteConsultasIaException} si el proyecto ya no tiene consultas. */
	public void validar(long proyectoId) {
		if (limite > 0 && registro.countByProyectoId(proyectoId) >= limite) {
			throw new LimiteConsultasIaException(limite);
		}
	}

	public UsoConsultasIa uso(long proyectoId) {
		long usadas = registro.countByProyectoId(proyectoId);
		return new UsoConsultasIa(usadas, limite, Math.max(0, limite - usadas));
	}
}
