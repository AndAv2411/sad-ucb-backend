package bo.edu.ucb.saducb.shared.ia;

/**
 * Cuánto respaldo normativo tuvo una consulta a la IA (2026-10-08). Desde ese día la IA sugiere también sin base de
 * conocimientos, con los datos del proyecto y sin citar normas, y la pantalla lo avisa.
 */
public enum RespaldoNormativo {
	/** Hubo fragmentos de la base que tienen que ver con la consulta: las citas se comprueban contra ellos. */
	NORMATIVO,
	/** No hay ningún documento incorporado a la base (o solo de otro modelo de embeddings, sin reindexar). */
	BASE_VACIA,
	/** Hay documentos, pero ningún fragmento quedó cerca de la consulta: el tema no está en la base. */
	SIN_FRAGMENTOS_RELEVANTES;

	/** Un servicio de IA anterior al 2026-10-08 no manda el campo: si citó normas, las tuvo. */
	static RespaldoNormativo de(Object valor, boolean huboNormas) {
		if (valor instanceof String texto) {
			for (RespaldoNormativo r : values()) {
				if (r.name().equals(texto)) {
					return r;
				}
			}
		}
		return huboNormas ? NORMATIVO : SIN_FRAGMENTOS_RELEVANTES;
	}
}
