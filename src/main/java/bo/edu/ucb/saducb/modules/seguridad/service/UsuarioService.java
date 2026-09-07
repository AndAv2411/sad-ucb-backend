package bo.edu.ucb.saducb.modules.seguridad.service;

import bo.edu.ucb.saducb.common.exception.AutoBloqueoSuperadminException;
import bo.edu.ucb.saducb.common.exception.EmailYaRegistradoException;
import bo.edu.ucb.saducb.common.exception.UsuarioNoEncontradoException;
import bo.edu.ucb.saducb.modules.seguridad.dto.UsuarioCreateRequest;
import bo.edu.ucb.saducb.modules.seguridad.dto.UsuarioResponse;
import bo.edu.ucb.saducb.modules.seguridad.dto.UsuarioUpdateRequest;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UsuarioService {

	// Español neutro (tuteo), no voseo — convención de la API para todo mensaje que el frontend
	// muestra tal cual al usuario (ver HANDOFF.md). Constante porque el mismo mensaje aplica a los
	// dos caminos que llevan a "te desactivarías a vos mismo" (eliminar y actualizar con activo:false).
	private static final String MENSAJE_AUTOBLOQUEO_DESACTIVAR =
			"No puedes desactivar tu propia cuenta: el sistema opera con un único SUPERADMIN, así que te "
					+ "quedarías sin acceso para administrarlo.";

	private final UsuarioRepository usuarioRepository;
	private final PasswordEncoder passwordEncoder;

	public UsuarioService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
		this.usuarioRepository = usuarioRepository;
		this.passwordEncoder = passwordEncoder;
	}

	public Page<UsuarioResponse> listar(String q, Boolean activo, Pageable pageable) {
		String qNormalizado = (q == null || q.isBlank()) ? null : q.trim();
		String patron = (qNormalizado == null) ? null : "%" + qNormalizado.toLowerCase() + "%";
		return usuarioRepository.buscar(patron, activo, pageable).map(UsuarioResponse::desde);
	}

	@Transactional
	public UsuarioResponse crear(UsuarioCreateRequest request) {
		if (usuarioRepository.existsByEmail(request.email())) {
			throw new EmailYaRegistradoException(request.email());
		}
		Usuario usuario = new Usuario();
		usuario.setNombre(request.nombre());
		usuario.setEmail(request.email());
		usuario.setPasswordHash(passwordEncoder.encode(request.password()));
		usuario.setRolSistema(request.rolSistema());
		usuario.setActivo(true);
		return UsuarioResponse.desde(usuarioRepository.save(usuario));
	}

	@Transactional
	public UsuarioResponse actualizar(Long id, UsuarioUpdateRequest request, Long solicitanteId) {
		Usuario usuario = usuarioRepository.findById(id)
				.orElseThrow(() -> new UsuarioNoEncontradoException(id));
		if (id.equals(solicitanteId)) {
			if (!request.activo()) {
				throw new AutoBloqueoSuperadminException(MENSAJE_AUTOBLOQUEO_DESACTIVAR);
			}
			if (request.rolSistema() != RolSistema.SUPERADMIN) {
				throw new AutoBloqueoSuperadminException(
						"No puedes quitarte a ti mismo el rol de SUPERADMIN: te quedarías sin acceso para "
								+ "administrar el sistema.");
			}
		}
		if (!usuario.getEmail().equals(request.email()) && usuarioRepository.existsByEmail(request.email())) {
			throw new EmailYaRegistradoException(request.email());
		}
		usuario.setNombre(request.nombre());
		usuario.setEmail(request.email());
		usuario.setRolSistema(request.rolSistema());
		usuario.setActivo(request.activo());
		garantizarQuedaUnSuperadminActivo();
		return UsuarioResponse.desde(usuario);
	}

	@Transactional
	public void eliminar(Long id, Long solicitanteId) {
		if (id.equals(solicitanteId)) {
			throw new AutoBloqueoSuperadminException(MENSAJE_AUTOBLOQUEO_DESACTIVAR);
		}
		Usuario usuario = usuarioRepository.findById(id)
				.orElseThrow(() -> new UsuarioNoEncontradoException(id));
		usuario.setActivo(false);
		garantizarQuedaUnSuperadminActivo();
	}

	// Defensa en profundidad, NO la regla que sostiene la invariante — no la borres pensando que es
	// redundante con los chequeos de arriba. Esos tres chequeos (no desactivarte, no degradarte, no
	// eliminarte a vos mismo) ya garantizan matemáticamente que siempre quede un SUPERADMIN activo:
	// quien ejecuta la acción está activo por definición (tiene un token válido) y no puede tocarse a
	// sí mismo. Esta red es para código futuro que modifique usuarios sin pasar por estos dos métodos
	// (un borrado físico, una importación masiva) y que por descuido rompa la invariante igual.
	private void garantizarQuedaUnSuperadminActivo() {
		if (!usuarioRepository.existsByRolSistemaAndActivoTrue(RolSistema.SUPERADMIN)) {
			throw new AutoBloqueoSuperadminException(
					"Esta acción dejaría al sistema sin ningún SUPERADMIN activo.");
		}
	}
}
