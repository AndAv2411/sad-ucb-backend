package bo.edu.ucb.saducb.shared.ia;

import bo.edu.ucb.saducb.common.exception.ConsultaIaEnCursoException;
import bo.edu.ucb.saducb.common.exception.IaOcupadaException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Qué consultas a la IA están en curso (2026-09-29), con dos topes:
 *
 * <ul>
 *   <li><b>Una a la vez por sub-fase.</b> Cada consulta tarda uno o dos minutos con el modelo local: una segunda para la
 *       misma sub-fase —otra pestaña, un compañero, alguien que volvió y apretó de nuevo— quedaba en cola detrás de la
 *       primera, tardaba el doble y podía pasar el tope de espera, para terminar dando las mismas sugerencias. Ahora
 *       recibe 409 «Consulta en curso».
 *   <li><b>Un máximo en todo el sistema</b> (2026-10-08, {@code sad-ucb.ia.consultas-simultaneas}, 1 por omisión). El
 *       modelo local atiende de a una: con varios grupos consultando a la vez, las consultas se encolaban en Ollama y
 *       pasaban los topes de 4 y 5 minutos sin respuesta. Ahora la que no entra recibe enseguida 409 «IA ocupada». Con un
 *       proveedor en la nube se puede subir (ver NEXT_STEPS.md).
 * </ul>
 *
 * <p><b>Vive en memoria</b>, así que vale para una instancia del backend. Si en Cloud Run hubiera varias, dos
 * consultas podrían caer en instancias distintas; un bloqueo en la base no sirve acá, porque obligaría a tener una
 * conexión tomada durante el minuto de la consulta, que es justo lo que los servicios de sugerencias evitan. Para la
 * demostración (una instancia) alcanza; está anotado en NEXT_STEPS.md.
 */
@Component
public class ConsultasIaEnCurso {

	private final Set<Long> fases = ConcurrentHashMap.newKeySet();
	private final Semaphore cupos;

	public ConsultasIaEnCurso(@Value("${sad-ucb.ia.consultas-simultaneas:1}") int simultaneas) {
		this.cupos = new Semaphore(Math.max(1, simultaneas));
	}

	/**
	 * Toma la sub-fase y un cupo, o lanza: {@link ConsultaIaEnCursoException} si esa sub-fase ya tiene una en curso,
	 * {@link IaOcupadaException} si no queda cupo. Si toma, hay que llamar a {@link #soltar} en un {@code finally}.
	 */
	public void tomar(long faseId) {
		if (!fases.add(faseId)) {
			throw new ConsultaIaEnCursoException();
		}
		if (!cupos.tryAcquire()) {
			fases.remove(faseId);
			throw new IaOcupadaException();
		}
	}

	/** Siempre en un finally después de {@link #tomar}: una consulta que falla también libera la sub-fase y el cupo. */
	public void soltar(long faseId) {
		if (fases.remove(faseId)) {
			cupos.release();
		}
	}
}
