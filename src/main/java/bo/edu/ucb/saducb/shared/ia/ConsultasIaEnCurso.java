package bo.edu.ucb.saducb.shared.ia;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/**
 * Qué sub-fases tienen una consulta a la IA en curso (2026-09-29). Una a la vez por sub-fase.
 *
 * <p>Cada consulta tarda uno o dos minutos con el modelo local, y el modelo atiende de a una: una segunda consulta
 * para la misma sub-fase —otra pestaña, un compañero del equipo, alguien que volvió a la pantalla y apretó de nuevo—
 * quedaba en cola detrás de la primera, tardaba el doble y podía pasar el tope de espera, para terminar dando las
 * mismas sugerencias. Ahora la segunda recibe un 409 que dice que espere.
 *
 * <p><b>Vive en memoria</b>, así que vale para una instancia del backend. Si en Cloud Run hubiera varias, dos
 * consultas a la misma sub-fase podrían caer en instancias distintas; un bloqueo en la base no sirve acá, porque
 * obligaría a tener una conexión tomada durante el minuto de la consulta, que es justo lo que los servicios de
 * sugerencias evitan. Para la demostración (una instancia) alcanza; está anotado en NEXT_STEPS.md.
 */
@Component
public class ConsultasIaEnCurso {

	private final Set<Long> fases = ConcurrentHashMap.newKeySet();

	/** true si la tomó; false si ya había una en curso para esa sub-fase. */
	public boolean tomar(long faseId) {
		return fases.add(faseId);
	}

	/** Siempre en un finally: una consulta que falla también libera la sub-fase. */
	public void soltar(long faseId) {
		fases.remove(faseId);
	}
}
