package bo.edu.ucb.saducb.modules.flujograma.entity;

/**
 * El flujograma de un ciclo en la 3.2 (V63, P8). En la base solo se guardan {@code APROBADO} y {@code RECHAZADO}:
 * {@code PENDIENTE} es no tener decisión, o tener una tomada sobre otros archivos (ver {@code FlujogramasDeLaFase}).
 */
public enum EstadoFlujograma {
	PENDIENTE,
	APROBADO,
	RECHAZADO
}
