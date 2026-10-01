package bo.edu.ucb.saducb.common.exception;

/**
 * Una operación de versiones de evidencia (V38) que no corresponde: subir una versión nueva de un archivo que ya fue
 * reemplazado o de uno que no admite versiones, o borrar una versión que no es la vigente. Responde 409.
 */
public class VersionEvidenciaException extends RuntimeException {

	public VersionEvidenciaException(String mensaje) {
		super(mensaje);
	}
}
