package bo.edu.ucb.saducb.shared.ia;

/**
 * Cuántas consultas a la IA lleva un proyecto.
 *
 * @param usadas las que la IA respondió
 * @param limite el tope por proyecto; 0 si no hay límite
 * @param restantes las que quedan; 0 si no hay límite o si se agotaron
 */
public record UsoConsultasIa(long usadas, int limite, long restantes) {}
