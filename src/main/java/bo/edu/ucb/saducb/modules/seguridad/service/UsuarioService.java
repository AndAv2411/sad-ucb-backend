package bo.edu.ucb.saducb.modules.seguridad.service;

import bo.edu.ucb.saducb.common.exception.EmailYaRegistradoException;
import bo.edu.ucb.saducb.common.exception.UsuarioNoEncontradoException;
import bo.edu.ucb.saducb.modules.seguridad.dto.UsuarioCreateRequest;
import bo.edu.ucb.saducb.modules.seguridad.dto.UsuarioResponse;
import bo.edu.ucb.saducb.modules.seguridad.dto.UsuarioUpdateRequest;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UsuarioService {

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
	public UsuarioResponse actualizar(Long id, UsuarioUpdateRequest request) {
		Usuario usuario = usuarioRepository.findById(id)
				.orElseThrow(() -> new UsuarioNoEncontradoException(id));
		if (!usuario.getEmail().equals(request.email()) && usuarioRepository.existsByEmail(request.email())) {
			throw new EmailYaRegistradoException(request.email());
		}
		usuario.setNombre(request.nombre());
		usuario.setEmail(request.email());
		usuario.setRolSistema(request.rolSistema());
		usuario.setActivo(request.activo());
		return UsuarioResponse.desde(usuario);
	}

	@Transactional
	public void eliminar(Long id) {
		Usuario usuario = usuarioRepository.findById(id)
				.orElseThrow(() -> new UsuarioNoEncontradoException(id));
		usuario.setActivo(false);
	}
}
