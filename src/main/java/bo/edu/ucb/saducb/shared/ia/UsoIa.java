package bo.edu.ucb.saducb.shared.ia;

/**
 * Para qué se consulta la base de conocimientos de la IA (2026-10-09). Cada documento del diccionario puede limitarse a
 * algunos usos ({@code diccionario_documento.usos_ia}, V60); sin límite, sirve para todos, también los que se agreguen.
 *
 * <p>Para una IA nueva: un valor más acá, con su etiqueta, y pasar su uso al pedir los documentos excluidos
 * ({@code DocumentosPorUsoIa}). La pantalla del diccionario lee esta lista del backend: no hay que tocarla.
 */
public enum UsoIa {
	RIESGOS("Riesgos (4.3)"),
	PROCEDIMIENTOS("Programa de auditoría (5.3)"),
	ASUNTOS_CLAVE("Asuntos clave (5.1)"),
	PREGUNTAS_CONTROL("Cuestionario de control interno (3.1)");

	private final String etiqueta;

	UsoIa(String etiqueta) {
		this.etiqueta = etiqueta;
	}

	public String getEtiqueta() {
		return etiqueta;
	}
}
