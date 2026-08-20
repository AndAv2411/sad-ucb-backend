package bo.edu.ucb.saducb.modules.proyecto.dto;

import bo.edu.ucb.saducb.modules.proyecto.entity.ProyectoMiembro;
import bo.edu.ucb.saducb.modules.proyecto.entity.RolProyecto;

public record MiembroResponse(Long usuarioId, String nombre, String email, RolProyecto rol) {

	public static MiembroResponse desde(ProyectoMiembro miembro, String nombre, String email) {
		return new MiembroResponse(miembro.getUsuarioId(), nombre, email, miembro.getRol());
	}
}
