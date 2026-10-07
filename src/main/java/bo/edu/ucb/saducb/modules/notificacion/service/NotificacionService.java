package bo.edu.ucb.saducb.modules.notificacion.service;

import bo.edu.ucb.saducb.common.exception.NotificacionNoEncontradaException;
import bo.edu.ucb.saducb.modules.notificacion.dto.NotificacionResponse;
import bo.edu.ucb.saducb.modules.notificacion.entity.Notificacion;
import bo.edu.ucb.saducb.modules.notificacion.repository.NotificacionRepository;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificacionService {

	private final NotificacionRepository notificacionRepository;
	private final UsuarioRepository usuarioRepository;

	public NotificacionService(NotificacionRepository notificacionRepository, UsuarioRepository usuarioRepository) {
		this.notificacionRepository = notificacionRepository;
		this.usuarioRepository = usuarioRepository;
	}

	@Transactional
	public void notificar(Long usuarioId, Long proyectoId, Long faseId, String mensaje) {
		Notificacion notificacion = new Notificacion();
		notificacion.setUsuarioId(usuarioId);
		notificacion.setProyectoId(proyectoId);
		notificacion.setFaseId(faseId);
		notificacion.setMensaje(mensaje);
		notificacion.setActorId(usuarioAutenticado());
		notificacion.setLeido(false);
		notificacionRepository.save(notificacion);
	}

	/**
	 * Un aviso que no viene de una persona sino del sistema (V50: los recordatorios de las notas): sin actor, aunque se
	 * genere durante la petición de alguien. Si no, el recordatorio aparecería como mandado por uno mismo.
	 */
	@Transactional
	public void notificarDelSistema(Long usuarioId, Long proyectoId, Long faseId, String mensaje) {
		Notificacion notificacion = new Notificacion();
		notificacion.setUsuarioId(usuarioId);
		notificacion.setProyectoId(proyectoId);
		notificacion.setFaseId(faseId);
		notificacion.setMensaje(mensaje);
		notificacion.setActorId(null);
		notificacion.setLeido(false);
		notificacionRepository.save(notificacion);
	}

	/** Con el nombre de quien hizo cada acción: una sola consulta por página, no una por notificación. */
	public Page<NotificacionResponse> listarPropias(Long usuarioId, Pageable pageable) {
		Page<Notificacion> pagina = notificacionRepository.findByUsuarioIdOrderByCreadoEnDesc(usuarioId, pageable);
		Set<Long> actores = pagina.stream()
				.map(Notificacion::getActorId)
				.filter(Objects::nonNull)
				.collect(Collectors.toSet());
		Map<Long, String> nombres = usuarioRepository.findAllById(actores).stream()
				.collect(Collectors.toMap(Usuario::getId, Usuario::getNombre));
		return pagina.map(n -> NotificacionResponse.desde(n, nombres.get(n.getActorId())));
	}

	/**
	 * Quién está haciendo la acción que se avisa: el usuario de la sesión. Así ningún servicio que notifica tiene que
	 * pasarlo, y lo que no viene de una petición (una tarea programada) queda sin autor.
	 */
	private static Long usuarioAutenticado() {
		Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
		return autenticacion != null && autenticacion.getPrincipal() instanceof CustomUserDetails usuario
				? usuario.getUsuario().getId()
				: null;
	}

	@Transactional
	public void marcarLeida(Long notificacionId, Long usuarioId) {
		Notificacion notificacion = notificacionRepository
				.findById(notificacionId)
				.filter(n -> n.getUsuarioId().equals(usuarioId))
				.orElseThrow(() -> new NotificacionNoEncontradaException(notificacionId));
		notificacion.setLeido(true);
	}
}
