package bo.edu.ucb.saducb.modules.seguridad.dto;

import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;

public record UsuarioResponse(Long id, String nombre, String email, RolSistema rolSistema, boolean activo) {

	public static UsuarioResponse desde(Usuario usuario) {
		return new UsuarioResponse(
				usuario.getId(), usuario.getNombre(), usuario.getEmail(), usuario.getRolSistema(), usuario.isActivo());
	}
}
