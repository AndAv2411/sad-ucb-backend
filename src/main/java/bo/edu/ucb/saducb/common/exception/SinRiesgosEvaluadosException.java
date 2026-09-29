package bo.edu.ucb.saducb.common.exception;

/**
 * Se pidieron procedimientos a la IA sin ningún riesgo en la matriz de 4.3. Un programa de auditoría responde a
 * riesgos valorados (NIA 330): sin riesgos, no hay a qué proponer una respuesta.
 */
public class SinRiesgosEvaluadosException extends RuntimeException {

	public SinRiesgosEvaluadosException() {
		super("La matriz de riesgos de 4.3 está vacía. La IA propone procedimientos para responder a los riesgos "
				+ "evaluados: registra primero al menos uno.");
	}
}
