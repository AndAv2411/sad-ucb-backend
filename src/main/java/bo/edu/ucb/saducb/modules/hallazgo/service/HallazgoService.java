package bo.edu.ucb.saducb.modules.hallazgo.service;

import bo.edu.ucb.saducb.common.exception.HallazgoNoEncontradoException;
import bo.edu.ucb.saducb.modules.actividad.entity.TipoActividad;
import bo.edu.ucb.saducb.modules.actividad.service.ActividadProyectoService;
import bo.edu.ucb.saducb.modules.hallazgo.dto.HallazgoRequest;
import bo.edu.ucb.saducb.modules.hallazgo.dto.HallazgoResponse;
import bo.edu.ucb.saducb.modules.hallazgo.entity.Hallazgo;
import bo.edu.ucb.saducb.modules.hallazgo.repository.HallazgoRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HallazgoService {

	private final HallazgoRepository hallazgoRepository;
	private final ActividadProyectoService actividadService;

	public HallazgoService(HallazgoRepository hallazgoRepository, ActividadProyectoService actividadService) {
		this.hallazgoRepository = hallazgoRepository;
		this.actividadService = actividadService;
	}

	@Transactional(readOnly = true)
	public List<HallazgoResponse> listar(Long proyectoId) {
		return hallazgoRepository.findByProyectoIdOrderByCreadoEnDesc(proyectoId).stream()
				.map(HallazgoResponse::desde)
				.toList();
	}

	@Transactional
	public HallazgoResponse crear(Long proyectoId, HallazgoRequest request, Long usuarioId) {
		Hallazgo h = new Hallazgo();
		h.setProyectoId(proyectoId);
		h.setCreadoPor(usuarioId);
		copiarCampos(h, request);
		hallazgoRepository.save(h);
		actividadService.registrar(proyectoId, null, TipoActividad.HALLAZGO_CREADO, "condicion", h.getCondicion());
		return HallazgoResponse.desde(h);
	}

	@Transactional
	public HallazgoResponse actualizar(Long hallazgoId, HallazgoRequest request) {
		Hallazgo h = obtenerHallazgo(hallazgoId);
		copiarCampos(h, request);
		hallazgoRepository.save(h);
		return HallazgoResponse.desde(h);
	}

	@Transactional
	public void eliminar(Long hallazgoId) {
		Hallazgo h = obtenerHallazgo(hallazgoId);
		actividadService.registrar(h.getProyectoId(), null, TipoActividad.HALLAZGO_BORRADO, "condicion", h.getCondicion());
		hallazgoRepository.delete(h);
	}

	private void copiarCampos(Hallazgo h, HallazgoRequest request) {
		h.setCondicion(request.condicion());
		h.setCriterio(request.criterio());
		h.setCausa(request.causa());
		h.setEfecto(request.efecto());
		h.setRecomendacion(request.recomendacion());
	}

	private Hallazgo obtenerHallazgo(Long id) {
		return hallazgoRepository.findById(id).orElseThrow(() -> new HallazgoNoEncontradoException(id));
	}
}
