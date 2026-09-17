package bo.edu.ucb.saducb.security;

import bo.edu.ucb.saducb.modules.proyecto.entity.ProyectoMiembro;
import bo.edu.ucb.saducb.modules.proyecto.entity.RolProyecto;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoMiembroRepository;
import java.util.Optional;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
public class ProyectoMembresiaCache {

	static final String NOMBRE = "proyectoMembresia";

	private final ProyectoMiembroRepository proyectoMiembroRepository;
	private final CacheManager cacheManager;

	public ProyectoMembresiaCache(ProyectoMiembroRepository proyectoMiembroRepository, CacheManager cacheManager) {
		this.proyectoMiembroRepository = proyectoMiembroRepository;
		this.cacheManager = cacheManager;
	}

	@Cacheable(cacheNames = NOMBRE, key = "#proyectoId + ':' + #usuarioId")
	public Optional<RolProyecto> rolDe(Long proyectoId, Long usuarioId) {
		return proyectoMiembroRepository.findByProyectoIdAndUsuarioId(proyectoId, usuarioId).map(ProyectoMiembro::getRol);
	}

	/**
	 * Descarta lo cacheado para esa membresía. Lo llama todo lo que la crea, la quita o le cambia el rol.
	 *
	 * Hasta el 2026-09-16 no se invalidaba nunca y el permiso viejo duraba hasta que vencía el TTL (60 s): quien
	 * consultó un proyecto antes de aceptar la invitación recibía 403 durante un minuto, un miembro quitado
	 * conservaba el acceso y un rol cambiado seguía aplicando el anterior.
	 *
	 * Se descarta dos veces, ahora y al confirmar la transacción. Solo la primera no alcanza: una petición que
	 * llegue antes del commit todavía lee la fila vieja y la vuelve a cachear. Solo la segunda tampoco: dentro de
	 * la misma transacción se seguiría viendo el rol anterior. No es {@code @CacheEvict} porque esa anotación
	 * descarta una única vez y sin esperar al commit.
	 */
	public void invalidar(Long proyectoId, Long usuarioId) {
		Cache cache = cacheManager.getCache(NOMBRE);
		if (cache == null) {
			return;
		}
		String clave = proyectoId + ":" + usuarioId;
		cache.evict(clave);
		if (TransactionSynchronizationManager.isSynchronizationActive()) {
			TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
				@Override
				public void afterCommit() {
					cache.evict(clave);
				}
			});
		}
	}
}
