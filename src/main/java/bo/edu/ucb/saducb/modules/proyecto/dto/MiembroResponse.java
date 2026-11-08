package bo.edu.ucb.saducb.modules.proyecto.dto;

import bo.edu.ucb.saducb.modules.proyecto.entity.ProyectoMiembro;
import bo.edu.ucb.saducb.modules.proyecto.entity.RolProyecto;
import java.time.OffsetDateTime;

/**
 * Con la declaración de independencia (V71): {@code independenciaDeclaradaEn} ({@code null}, pendiente) y si informó una
 * situación. El texto de la situación ({@code independenciaSituacion}) solo lo ven el propio miembro, la dirección del
 * proyecto (gerente, supervisor o socio) y el administrador; para los demás va en {@code null}.
 */
public record MiembroResponse(
		Long usuarioId,
		String nombre,
		String email,
		RolProyecto rol,
		OffsetDateTime independenciaDeclaradaEn,
		boolean independenciaConSituacion,
		String independenciaSituacion) {

	public static MiembroResponse desde(ProyectoMiembro miembro, String nombre, String email, boolean verSituacion) {
		String situacion = miembro.getIndependenciaSituacion();
		return new MiembroResponse(
				miembro.getUsuarioId(),
				nombre,
				email,
				miembro.getRol(),
				miembro.getIndependenciaDeclaradaEn(),
				situacion != null,
				verSituacion ? situacion : null);
	}
}
