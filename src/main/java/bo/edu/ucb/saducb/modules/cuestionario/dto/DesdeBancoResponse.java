package bo.edu.ucb.saducb.modules.cuestionario.dto;

import java.util.List;

/** Las preguntas que se agregaron, y cuántas se saltaron porque el destino (el ciclo, o sin ciclo) ya las tenía. */
public record DesdeBancoResponse(List<PreguntaCuestionarioResponse> creadas, int omitidas) {
}
