package bo.edu.ucb.saducb.modules.programa.dto;

import bo.edu.ucb.saducb.modules.programa.entity.Asercion;
import bo.edu.ucb.saducb.shared.ia.RespaldoNormativo;
import java.util.List;

/**
 * Sugerencias de procedimientos de la IA para el programa de 5.3. <b>No se guardó nada</b>: cada una se acepta —con su
 * justificación—, se edita o se descarta, y la aceptada entra por el alta normal con {@code sugeridoPorIa = true}.
 *
 * @param riesgosConsultados los riesgos de 4.3 para los que se pidieron procedimientos, en orden de prioridad
 * @param riesgosSinConsultar los que quedaron fuera por el tope de la consulta; se pueden pedir después, cuando los
 *     consultados ya tengan procedimientos
 * @param fuentesConsultadas lo que la IA leyó del proyecto además de los riesgos (materialidad, muestreo, …)
 */
public record SugerenciasProcedimientoResponse(
		List<Sugerencia> sugerencias,
		List<RiesgoConsultado> riesgosConsultados,
		int riesgosSinConsultar,
		List<String> normasConsultadas,
		/** Cuánto respaldo normativo tuvo la consulta (2026-10-08): sin base, la IA sugiere igual y no cita. */
		RespaldoNormativo respaldo,
		List<String> fuentesConsultadas,
		String modelo) {

	/** Los campos del alta de un procedimiento, más el porqué, que se muestra y no se guarda. */
	public record Sugerencia(
			Long riesgoId,
			String riesgoDescripcion,
			/** El ciclo del riesgo (V35): el procedimiento aceptado cae en el mismo grupo del programa. */
			Long cicloId,
			/**
			 * Para un riesgo sin ciclo, la cuenta que propuso la IA (V52); null con ciclo o si no la dio, y entonces
			 * hay que escribirla antes de aceptar.
			 */
			String cuenta,
			String procedimiento,
			List<Asercion> aserciones,
			String referenciaNia,
			String justificacion) {
	}

	public record RiesgoConsultado(Long id, String descripcion) {
	}
}
