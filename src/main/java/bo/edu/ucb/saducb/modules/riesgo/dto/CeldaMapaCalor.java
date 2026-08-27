package bo.edu.ucb.saducb.modules.riesgo.dto;

/**
 * Una celda de la grilla 5x5 impacto x probabilidad. El backend no clasifica en bandas
 * "bajo/moderado/alto" — eso queda como decisión visual del frontend sobre este dato crudo.
 */
public record CeldaMapaCalor(Short impacto, Short probabilidad, Short puntuacion, Long cantidadRiesgos) {
}
