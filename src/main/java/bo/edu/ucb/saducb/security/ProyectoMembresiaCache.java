package bo.edu.ucb.saducb.security;

import bo.edu.ucb.saducb.modules.proyecto.entity.ProyectoMiembro;
import bo.edu.ucb.saducb.modules.proyecto.entity.RolProyecto;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoMiembroRepository;
import java.util.Optional;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

@Component
public class ProyectoMembresiaCache {

	private final ProyectoMiembroRepository proyectoMiembroRepository;

	public ProyectoMembresiaCache(ProyectoMiembroRepository proyectoMiembroRepository) {
		this.proyectoMiembroRepository = proyectoMiembroRepository;
	}

	@Cacheable(cacheNames = "proyectoMembresia", key = "#proyectoId + ':' + #usuarioId")
	public Optional<RolProyecto> rolDe(Long proyectoId, Long usuarioId) {
		return proyectoMiembroRepository.findByProyectoIdAndUsuarioId(proyectoId, usuarioId).map(ProyectoMiembro::getRol);
	}
}
