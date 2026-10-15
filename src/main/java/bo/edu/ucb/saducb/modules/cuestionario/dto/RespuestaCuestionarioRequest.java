package bo.edu.ucb.saducb.modules.cuestionario.dto;

import bo.edu.ucb.saducb.modules.cuestionario.entity.RespuestaCuestionario;

/** Responder una pregunta aprobada (V62, P7): SI, NO o NO_APLICA; {@code null} borra la respuesta. */
public record RespuestaCuestionarioRequest(RespuestaCuestionario respuesta) {
}
