package bo.edu.ucb.saducb.common;

/**
 * Largos máximos que no salen del esquema.
 *
 * <p>Los topes de las columnas {@code VARCHAR(n)} van como literales en el {@code @Size} de cada
 * campo, al lado del nombre del campo, porque cada uno es distinto y se audita contra su línea del
 * DDL. Acá solo vive lo que **se repite y no tiene columna que lo justifique**.
 *
 * <p>{@link #MAX_TEXTO_LARGO} es exactamente eso: los campos de relato de las fases 1 y 2 son
 * {@code TEXT}, así que Postgres acepta lo que le manden y nunca provocan el 500 que sí provoca
 * pasarse de un {@code VARCHAR}. El tope es de cordura: sin él, cualquiera puede mandarle megabytes
 * de texto a la API salteándose la interfaz. El número es el mismo que el frontend ya aplica en
 * {@code src/schemas/limites.ts}; si algún día un campo necesita más, se sube en los dos lugares.
 */
public final class Limites {

	/** Tope de los campos de texto libre respaldados por columnas {@code TEXT}. */
	public static final int MAX_TEXTO_LARGO = 5000;

	/** La cuenta de un procedimiento del programa (5.3, V52): {@code procedimiento_auditoria.cuenta}. */
	public static final int MAX_CUENTA_PROCEDIMIENTO = 200;

	/** El título de un asunto clave de la 5.1 (V53): {@code asunto_clave.titulo}. */
	public static final int MAX_TITULO_ASUNTO_CLAVE = 200;

	/** La categoría de una pregunta del banco de control interno (V57, V58): {@code banco_pregunta.categoria}. */
	public static final int MAX_CATEGORIA_BANCO = 200;

	private Limites() {}
}
