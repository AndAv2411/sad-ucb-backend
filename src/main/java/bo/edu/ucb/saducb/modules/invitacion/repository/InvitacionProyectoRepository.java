package bo.edu.ucb.saducb.modules.invitacion.repository;

import bo.edu.ucb.saducb.modules.invitacion.entity.EstadoInvitacion;
import bo.edu.ucb.saducb.modules.invitacion.entity.InvitacionProyecto;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvitacionProyectoRepository extends JpaRepository<InvitacionProyecto, Long> {

	List<InvitacionProyecto> findByProyectoIdOrderByCreadoEnDesc(Long proyectoId);

	List<InvitacionProyecto> findByUsuarioInvitadoIdAndEstadoOrderByCreadoEnDesc(
			Long usuarioInvitadoId, EstadoInvitacion estado);

	boolean existsByProyectoIdAndUsuarioInvitadoIdAndEstado(
			Long proyectoId, Long usuarioInvitadoId, EstadoInvitacion estado);
}
