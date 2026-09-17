package bo.edu.ucb.saducb.common.exception;

/**
 * Se intentó subir o borrar una versión final del MPA con la sub-fase 5.2 ya preparada.
 *
 * El bloqueo es de la versión final y no del resto de la fase: lo que el equipo entrega para revisión tiene que
 * ser el documento que el revisor va a leer. Se levanta cuando un revisor observa la fase.
 */
public class MpaBloqueadoException extends RuntimeException {

	public MpaBloqueadoException() {
		super("El MPA está bloqueado porque la sub-fase se marcó como preparada. Para cambiar la versión final, "
				+ "un revisor tiene que observar la fase.");
	}
}
