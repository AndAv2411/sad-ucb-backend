package bo.edu.ucb.saducb.modules.muestreo.dto;

/**
 * Cómo se compara una columna de la población al filtrarla (2026-10-02, B6). Los de texto valen en cualquier columna
 * —comparan el texto tal como se guardó, sin distinguir mayúsculas—; los numéricos, solo en las columnas numéricas.
 * {@code IGUAL} vale en las dos: en una numérica compara el número, en una de texto el texto.
 */
public enum ModoFiltroPoblacion {
	CONTIENE(false),
	EMPIEZA(false),
	NO_CONTIENE(false),
	IGUAL(false),
	MAYOR(true),
	MAYOR_O_IGUAL(true),
	MENOR(true),
	MENOR_O_IGUAL(true);

	private final boolean soloNumerico;

	ModoFiltroPoblacion(boolean soloNumerico) {
		this.soloNumerico = soloNumerico;
	}

	/** Si solo tiene sentido en una columna numérica. */
	public boolean esSoloNumerico() {
		return soloNumerico;
	}
}
