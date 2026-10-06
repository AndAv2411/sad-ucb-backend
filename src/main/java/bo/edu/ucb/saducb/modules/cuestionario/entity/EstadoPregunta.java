package bo.edu.ucb.saducb.modules.cuestionario.entity;

/** El estado de una pregunta del cuestionario de la 3.1 (V48). Ver {@link PreguntaCuestionario}. */
public enum EstadoPregunta {
	/** Recién escrita, o editada después de revisarla: espera la revisión. */
	PENDIENTE,
	APROBADA,
	/** Con su motivo: hay que corregirla, y al corregirla vuelve a PENDIENTE. */
	RECHAZADA
}
