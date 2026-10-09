package bo.edu.ucb.saducb.modules.diccionario.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** En qué sugerencias de la IA se consulta un documento: códigos de {@code UsoIa}; vacía = en todas (V60). */
public record UsosIaRequest(@NotNull(message = "Indica los usos, o una lista vacía") @Size(max = 20) List<String> usos) {
}
