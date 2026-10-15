package bo.edu.ucb.saducb.modules.cuestionario.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Agregar preguntas del banco a la 3.1 (V57): se copian como si se hubieran escrito a mano. {@code cicloId}: uno de los
 * ciclos del proyecto, o null para dejarlas sin ciclo (V58). {@code seccionId}: una sección de ese destino, o null
 * (V61); van al final.
 */
public record DesdeBancoRequest(Long cicloId, @NotEmpty @Size(max = 200) List<@NotNull Long> preguntaIds, Long seccionId) {
}
