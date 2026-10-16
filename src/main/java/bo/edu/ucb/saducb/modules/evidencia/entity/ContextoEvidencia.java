package bo.edu.ucb.saducb.modules.evidencia.entity;

public enum ContextoEvidencia {
	CUESTIONARIO_CI,
	FLUJOGRAMA,
	ANALISIS_RIESGO,
	ESTADOS_FINANCIEROS,
	POBLACION_MUESTREO,
	MPA_BORRADOR,
	MPA_FINAL,
	PROGRAMA_AUDITORIA,
	OTRO,
	MATERIALIDAD,
	/** Subido a un hallazgo (V65, P6): sin sub-fase, sin versiones; se borra al quitarlo del hallazgo. */
	HALLAZGO
}
