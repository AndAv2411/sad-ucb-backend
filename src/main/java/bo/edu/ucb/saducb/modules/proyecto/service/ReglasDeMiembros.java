package bo.edu.ucb.saducb.modules.proyecto.service;

import bo.edu.ucb.saducb.common.exception.SoloDireccionException;
import bo.edu.ucb.saducb.modules.proyecto.entity.ProyectoMiembro;
import bo.edu.ucb.saducb.modules.proyecto.entity.RolProyecto;
import java.util.List;

/**
 * Quién puede dar qué rol y quitar a quién (revisión del 2026-11-29, hallazgos #1 y #2). Hasta entonces bastaba con ser
 * miembro: un JUNIOR sumaba (o invitaba) una segunda cuenta suya como SOCIO o GERENTE y con ella se aprobaba y se
 * calificaba, y podía quitar al socio si quedaba un gerente.
 *
 * <ul>
 *   <li>Un rol <b>operativo</b> (SENIOR, JUNIOR) lo da cualquier miembro: los estudiantes se suman entre ellos.
 *   <li>Un rol de <b>dirección</b> lo da la dirección, salvo que el proyecto todavía no tenga a nadie de dirección: si no,
 *       un proyecto creado por un JUNIOR solo no podría sumar nunca a su gerente o socio. (Quien crea el proyecto elige
 *       su rol, así que en un proyecto propio ya podía ser socio: la regla protege los proyectos que arma un docente.)
 *   <li>A otro miembro lo quita la dirección; cada uno puede irse por sí mismo.
 * </ul>
 * Usadas por {@code ProyectoService} (agregar y quitar) y {@code InvitacionService} (invitar), con la lista de miembros.
 */
public final class ReglasDeMiembros {

	private ReglasDeMiembros() {
	}

	public static void validarRolOtorgable(List<ProyectoMiembro> miembros, Long solicitanteId, RolProyecto rol) {
		if (!rol.esDireccion() || dirige(miembros, solicitanteId) || sinDireccion(miembros)) {
			return;
		}
		throw new SoloDireccionException(
				"Rol de dirección",
				"Solo la dirección del proyecto (gerente, supervisor o socio) puede dar un rol de dirección. Puedes sumar a "
						+ "tus compañeros como senior o junior.");
	}

	public static void validarQuitar(List<ProyectoMiembro> miembros, Long solicitanteId, Long quitadoId) {
		if (quitadoId.equals(solicitanteId) || dirige(miembros, solicitanteId) || sinDireccion(miembros)) {
			return;
		}
		throw new SoloDireccionException(
				"Quitar miembros",
				"Solo la dirección del proyecto (gerente, supervisor o socio) puede quitar a otro miembro. Puedes salir tú.");
	}

	private static boolean dirige(List<ProyectoMiembro> miembros, Long usuarioId) {
		return miembros.stream().anyMatch(m -> m.getUsuarioId().equals(usuarioId) && m.getRol().esDireccion());
	}

	private static boolean sinDireccion(List<ProyectoMiembro> miembros) {
		return miembros.stream().noneMatch(m -> m.getRol().esDireccion());
	}
}
