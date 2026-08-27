package bo.edu.ucb.saducb.modules.riesgo.service;

import bo.edu.ucb.saducb.common.exception.RiesgoNoEncontradoException;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.modules.riesgo.dto.CeldaMapaCalor;
import bo.edu.ucb.saducb.modules.riesgo.dto.ConteoCelda;
import bo.edu.ucb.saducb.modules.riesgo.dto.RiesgoRequest;
import bo.edu.ucb.saducb.modules.riesgo.dto.RiesgoResponse;
import bo.edu.ucb.saducb.modules.riesgo.entity.Riesgo;
import bo.edu.ucb.saducb.modules.riesgo.repository.RiesgoRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RiesgoService {

	private final RiesgoRepository riesgoRepository;
	private final FaseService faseService;

	public RiesgoService(RiesgoRepository riesgoRepository, FaseService faseService) {
		this.riesgoRepository = riesgoRepository;
		this.faseService = faseService;
	}

	@Transactional(readOnly = true)
	public List<RiesgoResponse> listar(Long faseId) {
		return riesgoRepository.findByFaseIdOrderByCreadoEnDesc(faseId).stream()
				.map(RiesgoResponse::desde)
				.toList();
	}

	@Transactional
	public RiesgoResponse crear(Long faseId, RiesgoRequest request) {
		faseService.validarNoAprobada(faseId);
		Riesgo r = new Riesgo();
		r.setFaseId(faseId);
		copiarCampos(r, request);
		riesgoRepository.saveAndFlush(r);
		return RiesgoResponse.desde(r);
	}

	@Transactional
	public RiesgoResponse actualizar(Long riesgoId, RiesgoRequest request) {
		Riesgo r = obtenerRiesgo(riesgoId);
		faseService.validarNoAprobada(r.getFaseId());
		copiarCampos(r, request);
		riesgoRepository.saveAndFlush(r);
		return RiesgoResponse.desde(r);
	}

	@Transactional
	public void eliminar(Long riesgoId) {
		Riesgo r = obtenerRiesgo(riesgoId);
		faseService.validarNoAprobada(r.getFaseId());
		riesgoRepository.delete(r);
	}

	@Transactional(readOnly = true)
	public List<CeldaMapaCalor> mapaCalor(Long faseId) {
		Map<String, Long> conteos = new HashMap<>();
		for (ConteoCelda c : riesgoRepository.contarPorCelda(faseId)) {
			conteos.put(c.impacto() + "-" + c.probabilidad(), c.cantidad());
		}
		List<CeldaMapaCalor> grilla = new java.util.ArrayList<>();
		for (short impacto = 1; impacto <= 5; impacto++) {
			for (short probabilidad = 1; probabilidad <= 5; probabilidad++) {
				long cantidad = conteos.getOrDefault(impacto + "-" + probabilidad, 0L);
				grilla.add(new CeldaMapaCalor(impacto, probabilidad, (short) (impacto * probabilidad), cantidad));
			}
		}
		return grilla;
	}

	private void copiarCampos(Riesgo r, RiesgoRequest request) {
		r.setDescripcion(request.descripcion());
		r.setCategoria(request.categoria());
		r.setManejoRiesgo(request.manejoRiesgo());
		r.setImpacto(request.impacto());
		r.setProbabilidad(request.probabilidad());
		r.setEstrategiaControl(request.estrategiaControl());
		r.setComentarios(request.comentarios());
		r.setReferenciaNia(request.referenciaNia());
	}

	private Riesgo obtenerRiesgo(Long id) {
		return riesgoRepository.findById(id).orElseThrow(() -> new RiesgoNoEncontradoException(id));
	}
}
