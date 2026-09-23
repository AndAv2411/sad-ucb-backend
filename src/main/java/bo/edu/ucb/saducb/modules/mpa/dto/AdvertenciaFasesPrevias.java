package bo.edu.ucb.saducb.modules.mpa.dto;

import bo.edu.ucb.saducb.modules.fase.dto.FaseResumenResponse;
import java.util.List;

/**
 * Aviso de que hay sub-fases anteriores sin empezar cuando se va a cerrar el MPA.
 *
 * <p>Es una <b>advertencia, no un bloqueo</b>: el MPA se puede subir igual. Hay motivos legitimos para adelantarlo
 * -un equipo que documenta en otro orden, una sub-fase que no aplica al encargo-, y el sistema no esta para
 * decidir eso. Lo que no puede pasar es que nadie se entere: el memorandum de planificacion resume el trabajo
 * previo, y si la mitad de ese trabajo figura como "Por iniciar", el documento esta diciendo algo que la propia
 * herramienta contradice.
 *
 * @param mensaje texto ya armado para mostrar tal cual. Nombra hasta tres sub-fases; si hay mas, las cuenta.
 * @param fases todas las que estan sin empezar, en orden, por si la pantalla quiere enlazarlas.
 */
public record AdvertenciaFasesPrevias(String mensaje, List<FaseResumenResponse> fases) {
}
