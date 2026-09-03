package bo.edu.ucb.saducb.common.exception;

public class BalanceMinimoRolException extends RuntimeException {

	public BalanceMinimoRolException(Long proyectoId, String tipoRol) {
		super("El proyecto " + proyectoId + " se quedaría sin ningún miembro con rol " + tipoRol
				+ " — agregá o invitá a otra persona con ese rol antes de continuar");
	}
}
