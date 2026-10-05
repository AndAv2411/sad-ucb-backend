package bo.edu.ucb.saducb.modules.dashboard.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * El panel gerencial del administrador (B3 del Dr. Mendoza, 2026-10-05): sobre **todos** los proyectos del sistema, o
 * los de un período académico. Los conteos van por clave de estado (`EN_PROCESO`, `APROBADO`…; `POR_INICIAR` es una
 * sub-fase sin estado), y una clave que no aparece vale cero.
 */
public record DashboardGerencialResponse(
		/** El filtro aplicado: un período `AAAA-N`, `SIN_PERIODO`, o `null` si son todos. */
		String periodo,
		long totalProyectos,
		/** Los períodos con algún proyecto, del más reciente al más viejo, para elegir el filtro (sin filtrar). */
		List<String> periodosDisponibles,
		List<ProyectosDelPeriodo> proyectosPorPeriodo,
		/** Las 12 sub-fases en el orden del catálogo, también las que no tienen nada. */
		List<SubFaseGerencial> subFases,
		/** El desempeño de los estudiantes según su nota, solo en agregados: ningún nombre (2026-10-05). */
		Desempeno desempeno) {

	/** `periodo` en `null`: los proyectos sin período asignado (anteriores a V10). */
	public record ProyectosDelPeriodo(String periodo, Map<String, Long> porEstado) {
	}

	/**
	 * Una sub-fase en todos los proyectos: en qué estado está en cada uno, cuántas veces se observó (cada «Observado»
	 * del historial cuenta, aunque sea la misma sub-fase de un mismo proyecto) y en cuántos proyectos se observó al
	 * menos una vez.
	 */
	public record SubFaseGerencial(
			String codigo, String nombre, Map<String, Long> porEstado, long observaciones, long proyectosObservados) {
	}

	/**
	 * Las notas de las evaluaciones (0 a 100) por tramo, con la aprobación en 60 (decisión del autor, 2026-10-05):
	 * `REPROBADO` menos de 60, `REGULAR` de 60 a 70, `BUENO` más de 70 hasta 85, `EXCELENTE` más de 85. Cada evaluación
	 * es un estudiante en un proyecto: quien está en dos proyectos cuenta dos veces. `promedio` en `null` si no hay
	 * ninguna. Las evaluaciones sin nota no cuentan.
	 */
	public record Desempeno(long evaluaciones, BigDecimal promedio, Map<String, Long> porTramo) {
	}
}
