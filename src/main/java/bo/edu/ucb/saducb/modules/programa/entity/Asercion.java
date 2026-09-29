package bo.edu.ucb.saducb.modules.programa.entity;

/**
 * Las afirmaciones de la NIA 315 (Revisada) sobre las que un procedimiento obtiene evidencia. Van las dos familias
 * en una sola lista —transacciones (ocurrencia, corte…) y saldos (existencia, derechos y obligaciones…)—, porque un
 * programa de auditoría mezcla las dos y el estudiante elige la que corresponde.
 */
public enum Asercion {
	EXISTENCIA,
	OCURRENCIA,
	INTEGRIDAD,
	EXACTITUD,
	VALORACION,
	CORTE,
	CLASIFICACION,
	DERECHOS_OBLIGACIONES,
	PRESENTACION
}
