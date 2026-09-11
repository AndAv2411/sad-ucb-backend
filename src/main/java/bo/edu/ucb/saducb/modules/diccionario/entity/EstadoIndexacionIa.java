package bo.edu.ucb.saducb.modules.diccionario.entity;

/**
 * diccionario_documento.estado_ia. NULL —no un cuarto valor— significa que el documento no forma parte de la
 * base de conocimiento de la IA, igual que fase.estado usa NULL para "Por iniciar".
 */
public enum EstadoIndexacionIa {
	INDEXANDO,
	INDEXADO,
	ERROR
}
