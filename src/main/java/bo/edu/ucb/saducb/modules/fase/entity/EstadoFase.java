package bo.edu.ucb.saducb.modules.fase.entity;

public enum EstadoFase {
	/**
	 * Con contenido guardado y todavía sin preparar (V41, 2026-09-30). La pone el primer guardado
	 * ({@code FaseService.registrarEdicion}); "Por iniciar" sigue siendo {@code null}.
	 */
	EN_PROCESO,
	PREPARADO,
	/** Revisado por un GERENTE o SUPERVISOR; espera la aprobación del SOCIO (V37). */
	REVISADO,
	APROBADO,
	OBSERVADO
}
