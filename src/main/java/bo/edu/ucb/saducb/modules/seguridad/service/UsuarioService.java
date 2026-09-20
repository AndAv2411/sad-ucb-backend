package bo.edu.ucb.saducb.modules.seguridad.service;

import bo.edu.ucb.saducb.common.audit.AuditoriaService;
import bo.edu.ucb.saducb.common.exception.AutoBloqueoAdministradorException;
import bo.edu.ucb.saducb.common.exception.EmailYaRegistradoException;
import bo.edu.ucb.saducb.common.exception.UsuarioNoEncontradoException;
import bo.edu.ucb.saducb.modules.notificacion.service.NotificacionService;
import bo.edu.ucb.saducb.modules.seguridad.dto.UsuarioCreateRequest;
import bo.edu.ucb.saducb.modules.seguridad.dto.UsuarioResponse;
import bo.edu.ucb.saducb.modules.seguridad.dto.UsuarioUpdateRequest;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import java.util.LinkedHashMap;
import java.util.Map;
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
			"No puedes desactivar tu propia cuenta: perderías el acceso en el acto. Pídele a otro "
					+ "administrador que lo haga.";

	private final UsuarioRepository usuarioRepository;
	private final PasswordEncoder passwordEncoder;
	private final AuditoriaService auditoriaService;
	private final NotificacionService notificacionService;

	public UsuarioService(
			UsuarioRepository usuarioRepository,
			PasswordEncoder passwordEncoder,
			AuditoriaService auditoriaService,
			NotificacionService notificacionService) {
		this.usuarioRepository = usuarioRepository;
		this.passwordEncoder = passwordEncoder;
		this.auditoriaService = auditoriaService;
		this.notificacionService = notificacionService;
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
		Usuario creado = usuarioRepository.save(usuario);

		auditoriaService.registrar(
				"USUARIO_CREADO", detalle(creado, "rol", creado.getRolSistema().name()));
		if (creado.getRolSistema() == RolSistema.ADMINISTRADOR) {
			avisarALosDemasAdministradores(
					creado.getId(), "se creó la cuenta de administrador " + creado.getEmail() + ".");
		}
		return UsuarioResponse.desde(creado);
	}

	@Transactional
	public UsuarioResponse actualizar(Long id, UsuarioUpdateRequest request, Long solicitanteId) {
		Usuario usuario = usuarioRepository.findById(id)
				.orElseThrow(() -> new UsuarioNoEncontradoException(id));
		if (id.equals(solicitanteId)) {
			if (!request.activo()) {
				throw new AutoBloqueoAdministradorException(MENSAJE_AUTOBLOQUEO_DESACTIVAR);
			}
			if (request.rolSistema() != RolSistema.ADMINISTRADOR) {
				throw new AutoBloqueoAdministradorException(
						"No puedes quitarte a ti mismo el rol de ADMINISTRADOR: te quedarías sin acceso para "
								+ "administrar el sistema.");
			}
		}
		if (!usuario.getEmail().equals(request.email()) && usuarioRepository.existsByEmail(request.email())) {
			throw new EmailYaRegistradoException(request.email());
		}
		// Se leen ANTES de escribir: la bitácora cuenta de qué a qué, y eso no se puede reconstruir
		// después. Es el motivo por el que esto no se resuelve con @Auditable.
		RolSistema rolAnterior = usuario.getRolSistema();
		boolean activoAnterior = usuario.isActivo();

		usuario.setNombre(request.nombre());
		usuario.setEmail(request.email());
		usuario.setRolSistema(request.rolSistema());
		usuario.setActivo(request.activo());
		garantizarQuedaUnAdministradorActivo();

		if (rolAnterior != request.rolSistema()) {
			Map<String, Object> detalle = detalle(usuario, "de", rolAnterior.name());
			detalle.put("a", request.rolSistema().name());
			auditoriaService.registrar("USUARIO_ROL_CAMBIADO", detalle);
			// El aviso sale si el rol de administración entra o sale, no solo cuando entra: que a
			// alguien le quiten la administración es tan importante como que se la den.
			if (rolAnterior == RolSistema.ADMINISTRADOR || request.rolSistema() == RolSistema.ADMINISTRADOR) {
				avisarALosDemasAdministradores(
						usuario.getId(),
						request.rolSistema() == RolSistema.ADMINISTRADOR
								? "le dio el rol de administrador a " + usuario.getEmail() + "."
								: "le quitó el rol de administrador a " + usuario.getEmail() + ".");
			}
		}
		if (activoAnterior != request.activo()) {
			auditoriaService.registrar(
					request.activo() ? "USUARIO_REACTIVADO" : "USUARIO_DESACTIVADO", detalle(usuario));
			if (usuario.getRolSistema() == RolSistema.ADMINISTRADOR) {
				avisarALosDemasAdministradores(
						usuario.getId(),
						(request.activo() ? "reactivó" : "suspendió") + " al administrador " + usuario.getEmail() + ".");
			}
		}
		return UsuarioResponse.desde(usuario);
	}

	@Transactional
	public void eliminar(Long id, Long solicitanteId) {
		if (id.equals(solicitanteId)) {
			throw new AutoBloqueoAdministradorException(MENSAJE_AUTOBLOQUEO_DESACTIVAR);
		}
		Usuario usuario = usuarioRepository.findById(id)
				.orElseThrow(() -> new UsuarioNoEncontradoException(id));
		boolean yaEstabaInactivo = !usuario.isActivo();
		usuario.setActivo(false);
		garantizarQuedaUnAdministradorActivo();

		if (!yaEstabaInactivo) {
			auditoriaService.registrar("USUARIO_DESACTIVADO", detalle(usuario));
			if (usuario.getRolSistema() == RolSistema.ADMINISTRADOR) {
				avisarALosDemasAdministradores(
						usuario.getId(), "suspendió al administrador " + usuario.getEmail() + ".");
			}
		}
	}

	/**
	 * Detalle de la bitácora: id y correo del afectado, más los pares que le agregue quien llama.
	 *
	 * <p>Nunca la contraseña ni el hash. Esta lista blanca —y no un volcado del objeto— es la razón
	 * de ser de {@code AuditoriaService}: lo que no se nombra acá no llega a la bitácora.
	 */
	private Map<String, Object> detalle(Usuario usuario, Object... paresExtra) {
		Map<String, Object> detalle = new LinkedHashMap<>();
		detalle.put("usuarioId", usuario.getId());
		detalle.put("email", usuario.getEmail());
		for (int i = 0; i + 1 < paresExtra.length; i += 2) {
			detalle.put(paresExtra[i].toString(), paresExtra[i + 1]);
		}
		return detalle;
	}

	/**
	 * Aviso a los demás administradores cuando la administración cambia de manos.
	 *
	 * <p>Registrar no alcanza si nadie mira el registro: la norma pide monitoreo, no solo bitácora
	 * (ISO/IEC 27001 A.8.16). Acá el sistema admite varios administradores y cualquiera puede
	 * suspender a otro, así que el control que hace visible ese poder es que el resto se entere en el
	 * momento.
	 *
	 * <p>No se le avisa a quien ejecutó la acción (ya lo sabe) ni al afectado, que se entera al
	 * intentar entrar. Tampoco se avisa nada sobre usuarios comunes: eso llenaría la campana de ruido
	 * y escondería justo lo que importa.
	 */
	private void avisarALosDemasAdministradores(Long afectadoId, String queEscribir) {
		Long autorId = auditoriaService.usuarioAutenticadoId();
		String autor = usuarioRepository.findById(autorId == null ? -1L : autorId)
				.map(Usuario::getEmail)
				.orElse("Un administrador");
		String mensaje = autor + " " + queEscribir;
		for (Usuario admin : usuarioRepository.findByRolSistemaAndActivoTrue(RolSistema.ADMINISTRADOR)) {
			if (admin.getId().equals(autorId) || admin.getId().equals(afectadoId)) {
				continue;
			}
			notificacionService.notificar(admin.getId(), null, null, mensaje);
		}
	}

	// Defensa en profundidad, NO la regla que sostiene la invariante — no la borres pensando que es
	// redundante con los chequeos de arriba. Esos tres chequeos (no desactivarte, no degradarte, no
	// eliminarte a vos mismo) ya garantizan matemáticamente que siempre quede un ADMINISTRADOR activo:
	// quien ejecuta la acción está activo por definición (tiene un token válido) y no puede tocarse a
	// sí mismo. Esta red es para código futuro que modifique usuarios sin pasar por estos dos métodos
	// (un borrado físico, una importación masiva) y que por descuido rompa la invariante igual.
	private void garantizarQuedaUnAdministradorActivo() {
		if (!usuarioRepository.existsByRolSistemaAndActivoTrue(RolSistema.ADMINISTRADOR)) {
			throw new AutoBloqueoAdministradorException(
					"Esta acción dejaría al sistema sin ningún ADMINISTRADOR activo.");
		}
	}
}
