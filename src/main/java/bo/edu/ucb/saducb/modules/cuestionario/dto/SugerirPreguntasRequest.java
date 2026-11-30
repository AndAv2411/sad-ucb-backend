package bo.edu.ucb.saducb.modules.cuestionario.dto;

/**
 * Para qué ciclo se piden preguntas a la IA (V74). {@code cicloId} null: las preguntas sin ciclo, sobre el control
 * interno de la entidad en su conjunto.
 */
public record SugerirPreguntasRequest(Long cicloId) {
}
