package bo.edu.ucb.saducb.modules.notificacion.service;

import bo.edu.ucb.saducb.common.exception.NotificacionNoEncontradaException;
import bo.edu.ucb.saducb.modules.notificacion.dto.NotificacionResponse;
import bo.edu.ucb.saducb.modules.notificacion.entity.Notificacion;
import bo.edu.ucb.saducb.modules.notificacion.repository.NotificacionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificacionService {

	private final NotificacionRepository notificacionRepository;

	public NotificacionService(NotificacionRepository notificacionRepository) {
		this.notificacionRepository = notificacionRepository;
	}

	@Transactional
	public void notificar(Long usuarioId, Long proyectoId, Long faseId, String mensaje) {
		Notificacion notificacion = new Notificacion();
		notificacion.setUsuarioId(usuarioId);
		notificacion.setProyectoId(proyectoId);
		notificacion.setFaseId(faseId);
		notificacion.setMensaje(mensaje);
		notificacion.setLeido(false);
		notificacionRepository.save(notificacion);
	}

	public Page<NotificacionResponse> listarPropias(Long usuarioId, Pageable pageable) {
		return notificacionRepository.findByUsuarioIdOrderByCreadoEnDesc(usuarioId, pageable).map(NotificacionResponse::desde);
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
