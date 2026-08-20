package bo.edu.ucb.saducb.modules.notificacion.repository;

import bo.edu.ucb.saducb.modules.notificacion.entity.Notificacion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {

	long countByUsuarioIdAndLeidoFalse(Long usuarioId);
}
