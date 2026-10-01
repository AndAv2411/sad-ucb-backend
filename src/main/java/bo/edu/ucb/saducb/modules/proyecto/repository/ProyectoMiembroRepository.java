package bo.edu.ucb.saducb.modules.proyecto.repository;

import bo.edu.ucb.saducb.modules.proyecto.entity.ProyectoMiembro;
import bo.edu.ucb.saducb.modules.proyecto.entity.RolProyecto;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProyectoMiembroRepository extends JpaRepository<ProyectoMiembro, Long> {

	List<ProyectoMiembro> findByProyectoId(Long proyectoId);

	List<ProyectoMiembro> findByProyectoIdIn(java.util.Collection<Long> proyectoIds);

	/** Los roles del equipo de cada proyecto, en una consulta: para los avisos del listado (V37). */
	default java.util.Map<Long, List<RolProyecto>> rolesPorProyecto(java.util.Collection<Long> proyectoIds) {
		if (proyectoIds.isEmpty()) {
			return java.util.Map.of();
		}
		return findByProyectoIdIn(proyectoIds).stream()
				.collect(java.util.stream.Collectors.groupingBy(
						ProyectoMiembro::getProyectoId,
						java.util.stream.Collectors.mapping(ProyectoMiembro::getRol, java.util.stream.Collectors.toList())));
	}

	Optional<ProyectoMiembro> findByProyectoIdAndUsuarioId(Long proyectoId, Long usuarioId);

	boolean existsByProyectoIdAndUsuarioId(Long proyectoId, Long usuarioId);
}
