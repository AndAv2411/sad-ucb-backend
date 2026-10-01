package bo.edu.ucb.saducb.modules.dashboard.service;

import bo.edu.ucb.saducb.modules.dashboard.dto.DashboardResponse;
import bo.edu.ucb.saducb.modules.fase.dto.ProgresoFases;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.notificacion.repository.NotificacionRepository;
import bo.edu.ucb.saducb.modules.proyecto.dto.ProyectoListItemResponse;
import bo.edu.ucb.saducb.modules.proyecto.entity.EstadoProyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.RolProyecto;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoMiembroRepository;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

@Service
public class DashboardService {

	private static final int PROYECTOS_RECIENTES = 5;

	private final ProyectoRepository proyectoRepository;
	private final NotificacionRepository notificacionRepository;
	private final FaseRepository faseRepository;
	private final ProyectoMiembroRepository proyectoMiembroRepository;

	public DashboardService(
			ProyectoRepository proyectoRepository,
			NotificacionRepository notificacionRepository,
			FaseRepository faseRepository,
			ProyectoMiembroRepository proyectoMiembroRepository) {
		this.proyectoRepository = proyectoRepository;
		this.notificacionRepository = notificacionRepository;
		this.faseRepository = faseRepository;
		this.proyectoMiembroRepository = proyectoMiembroRepository;
	}

	public DashboardResponse obtener(Long usuarioId) {
		List<Proyecto> misProyectos =
				proyectoRepository.findRecientesPorMiembro(usuarioId, PageRequest.ofSize(PROYECTOS_RECIENTES));
		Map<Long, ProgresoFases> progreso =
				faseRepository.progresoPorProyecto(misProyectos.stream().map(Proyecto::getId).toList());

		Map<Long, List<RolProyecto>> roles =
				proyectoMiembroRepository.rolesPorProyecto(misProyectos.stream().map(Proyecto::getId).toList());

		Map<String, Long> contadores = new LinkedHashMap<>();
		for (EstadoProyecto estado : EstadoProyecto.values()) {
			contadores.put(estado.name(), 0L);
		}
		for (ProyectoRepository.ConteoPorEstado conteo : proyectoRepository.contarPorEstadoDeMiembro(usuarioId)) {
			contadores.put(conteo.getEstado().name(), conteo.getTotal());
		}

		long noLeidas = notificacionRepository.countByUsuarioIdAndLeidoFalse(usuarioId);

		return new DashboardResponse(
				misProyectos.stream()
						.map(p -> ProyectoListItemResponse.desde(
								p, progreso.get(p.getId()), roles.getOrDefault(p.getId(), List.of())))
						.toList(),
				contadores,
				noLeidas);
	}
}
