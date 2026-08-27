package bo.edu.ucb.saducb.modules.riesgo.dto;

/** Proyección interna de la consulta agregada de riesgos por celda (impacto, probabilidad). */
public record ConteoCelda(Short impacto, Short probabilidad, Long cantidad) {
}
