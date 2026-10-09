package bo.edu.ucb.saducb.modules.cuestionario.dto;

import java.util.List;

/** Lo que entró al banco de un lote, y cuántas se saltaron por repetidas. */
public record LoteBancoResponse(List<BancoPreguntaResponse> creadas, int omitidas) {
}
