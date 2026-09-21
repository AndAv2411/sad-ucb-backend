package bo.edu.ucb.saducb.modules.seguridad.service;

import bo.edu.ucb.saducb.common.audit.AuditoriaService;
import bo.edu.ucb.saducb.common.exception.AutoBloqueoAdministradorException;
import bo.edu.ucb.saducb.common.exception.EmailYaRegistradoException;
import bo.edu.ucb.saducb.common.exception.UsuarioNoEncontradoException;
import bo.edu.ucb.saducb.modules.notificacion.service.NotificacionService;
import bo.edu.ucb.saducb.modules.seguridad.dto.PasswordTemporalResponse;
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
	private final GeneradorPasswordTemporal generadorPasswordTemporal;

	public UsuarioService(
			UsuarioRepository usuarioRepository,
			PasswordEncoder passwordEncoder,
			AuditoriaService auditoriaService,
			NotificacionService notificacionService,
			GeneradorPasswordTemporal generadorPasswordTemporal) {
		this.usuarioRepository = usuarioRepository;
		this.passwordEncoder = passwordEncoder;
		this.auditoriaService = auditoriaService;
		this.notificacionService = notificacionService;
		this.generadorPasswordTemporal = generadorPasswordTemporal;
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
	 * Restablece la contraseña de otra persona: genera una al azar, la deja marcada como temporal y
	 * devuelve el valor en claro UNA sola vez, para que quien administra se lo entregue a mano.
	 *
	 * <p>Existe porque el sistema no manda correos, así que no hay ni puede haber un "olvidé mi
	 * contraseña". Hasta ahora una contraseña perdida era una cuenta perdida: la única salida era
	 * crear otra cuenta, con lo que la persona perdía su historial y las fases seguían apuntando al
	 * usuario viejo.
	 *
	 * <p>Los cuatro efectos, cada uno con su motivo:
	 *
	 * <ul>
	 *   <li><b>Cierra las sesiones abiertas del afectado</b> ({@code tokenGeneracion++}). Si se
	 *       restablece una contraseña es porque se perdió o porque se sospecha que alguien más la
	 *       tiene; dejar viva una sesión ya iniciada haría inútil el cambio.
	 *   <li><b>Marca la cuenta como temporal.</b> Es lo que hace que el rato en el que otra persona
	 *       conoce la contraseña se termine — ver {@code Usuario.passwordTemporal}.
	 *   <li><b>Queda en la bitácora.</b> Restablecer la contraseña de alguien es poder tomar su
	 *       cuenta; sin registro sería la forma silenciosa de hacerlo.
	 *   <li><b>Se le avisa al afectado</b>, y a los demás administradores si el afectado administra.
	 *       El aviso al afectado es el único caso en todo el módulo en que se le notifica algo a la
	 *       persona sobre la que se actúa: acá hace falta, porque es quien puede darse cuenta de que
	 *       nunca pidió ese restablecimiento.
	 * </ul>
	 *
	 * <p><b>Limitación asumida:</b> {@code Usuario} no tiene bloqueo optimista, así que dos
	 * administradores restableciendo a la misma persona a la vez dejan valer al último — el primero
	 * se queda con una contraseña anotada que ya no sirve. Agregar {@code @Version} a la entidad solo
	 * por este caso sería desproporcionado; se prefiere dejarlo dicho.
	 *
	 * @return la contraseña en claro, que no se puede volver a consultar
	 */
	@Transactional
	public PasswordTemporalResponse resetearPassword(Long id, Long solicitanteId) {
		// Sobre la cuenta propia no: la acción mataría la sesión de quien la pide en el mismo request
		// que le devuelve la contraseña, y quedaría mirando 401 en toda la pantalla. Para eso está
		// POST /auth/cambiar-password, que reautentica.
		if (id.equals(solicitanteId)) {
			throw new AutoBloqueoAdministradorException("No puedes restablecer tu propia contraseña desde "
					+ "aquí: cerrarías tu sesión en el acto. Cámbiala desde tu perfil.");
		}
		Usuario usuario = usuarioRepository.findById(id)
				.orElseThrow(() -> new UsuarioNoEncontradoException(id));

		String password = generadorPasswordTemporal.generar();
		usuario.setPasswordHash(passwordEncoder.encode(password));
		usuario.setPasswordTemporal(true);
		usuario.setTokenGeneracion(usuario.getTokenGeneracion() + 1);

		auditoriaService.registrar("USUARIO_PASSWORD_RESETEADO", detalle(usuario));
		// El texto NO puede pedirle que defina una contraseña, aunque sea lo que tiene que hacer: este
		// aviso es imposible de leer antes de haberlo hecho. Con la contraseña temporal puesta,
		// GET /notificaciones responde 403 (PasswordTemporalFilter) y el frontend no deja salir de la
		// pantalla de definir contraseña, que no tiene campana. Para cuando la persona llega a la
		// bandeja, ya definió la suya, y una instrucción en futuro sonaría a que quedó algo pendiente.
		//
		// Lo que sí sirve siempre es para lo que este aviso existe: que alguien note un
		// restablecimiento que nunca pidió. Por eso el mensaje es un hecho más una salida.
		notificacionService.notificar(
				usuario.getId(),
				null,
				null,
				emailDelAutor() + " restableció tu contraseña. Si no lo pediste, avisa a un administrador.");
		if (usuario.getRolSistema() == RolSistema.ADMINISTRADOR) {
			avisarALosDemasAdministradores(
					usuario.getId(), "restableció la contraseña del administrador " + usuario.getEmail() + ".");
		}
		return new PasswordTemporalResponse(password);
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
		String mensaje = emailDelAutor() + " " + queEscribir;
		for (Usuario admin : usuarioRepository.findByRolSistemaAndActivoTrue(RolSistema.ADMINISTRADOR)) {
			if (admin.getId().equals(autorId) || admin.getId().equals(afectadoId)) {
				continue;
			}
			notificacionService.notificar(admin.getId(), null, null, mensaje);
		}
	}

	/**
	 * Correo de quien está ejecutando la acción, para encabezar los avisos.
	 *
	 * <p>El respaldo genérico no es decorativo: {@code usuarioAutenticadoId()} devuelve null cuando
	 * no hay nadie autenticado (una tarea de arranque, un test que llama al servicio directo), y en
	 * ese caso el aviso tiene que salir igual. Un mensaje sin sujeto sería peor que uno impreciso.
	 */
	private String emailDelAutor() {
		Long autorId = auditoriaService.usuarioAutenticadoId();
		return usuarioRepository.findById(autorId == null ? -1L : autorId)
				.map(Usuario::getEmail)
				.orElse("Un administrador");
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
