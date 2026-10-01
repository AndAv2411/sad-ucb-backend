package bo.edu.ucb.saducb.modules.seguridad.dto;

import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;

/**
 * Cómo se ve un usuario en la API. Lo devuelven tanto los endpoints de administración
 * ({@code /usuarios}) como {@code /auth/me} y {@code /auth/register}.
 *
 * <p>{@code passwordTemporal} viaja en todos ellos a propósito, aunque en el alta siempre valga
 * false: en {@code /auth/me} es lo que el frontend necesita para mandar a la pantalla de definir
 * contraseña, y en el listado de {@code /usuarios} es lo que deja ver de un vistazo a quién le
 * restablecieron la contraseña y todavía no definió la suya.
 */
public record UsuarioResponse(
		Long id,
		String nombre,
		String email,
		RolSistema rolSistema,
		boolean activo,
		boolean passwordTemporal,
		// V40: una cuenta puede entrar con contraseña, con Google o con las dos. Sin contraseña, el perfil ofrece
		// definir una (confirmando con Google) en vez de cambiarla.
		boolean tienePassword,
		boolean vinculadoConGoogle) {

	public static UsuarioResponse desde(Usuario usuario) {
		return new UsuarioResponse(
				usuario.getId(),
				usuario.getNombre(),
				usuario.getEmail(),
				usuario.getRolSistema(),
				usuario.isActivo(),
				usuario.isPasswordTemporal(),
				usuario.getPasswordHash() != null,
				usuario.getGoogleSub() != null);
	}
}
