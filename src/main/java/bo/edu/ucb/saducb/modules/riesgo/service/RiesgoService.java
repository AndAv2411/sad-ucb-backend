package bo.edu.ucb.saducb.modules.riesgo.service;

import bo.edu.ucb.saducb.common.exception.FaseNoEncontradaException;
import bo.edu.ucb.saducb.modules.actividad.entity.TipoActividad;
import bo.edu.ucb.saducb.modules.actividad.service.ActividadProyectoService;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.modules.ciclo.repository.CicloAuditoriaRepository;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.common.exception.RiesgoNoEncontradoException;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.modules.riesgo.dto.CeldaMapaCalor;
import bo.edu.ucb.saducb.modules.riesgo.dto.ConteoCelda;
import bo.edu.ucb.saducb.modules.riesgo.dto.RiesgoRequest;
import bo.edu.ucb.saducb.modules.riesgo.dto.RiesgoResponse;
import bo.edu.ucb.saducb.modules.riesgo.entity.Riesgo;
import bo.edu.ucb.saducb.modules.riesgo.repository.RiesgoRepository;
import bo.edu.ucb.saducb.shared.ia.JustificacionAceptacion;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RiesgoService {

	private final RiesgoRepository riesgoRepository;
	private final FaseService faseService;
	private final FaseRepository faseRepository;
	private final CicloAuditoriaRepository cicloAuditoriaRepository;
	private final ActividadProyectoService actividadService;

	@PersistenceContext
	private EntityManager entityManager;

	public RiesgoService(
			RiesgoRepository riesgoRepository,
			FaseService faseService,
			FaseRepository faseRepository,
			CicloAuditoriaRepository cicloAuditoriaRepository,
			ActividadProyectoService actividadService) {
		this.riesgoRepository = riesgoRepository;
		this.faseService = faseService;
		this.faseRepository = faseRepository;
		this.cicloAuditoriaRepository = cicloAuditoriaRepository;
		this.actividadService = actividadService;
	}

	@Transactional(readOnly = true)
	public List<RiesgoResponse> listar(Long faseId) {
		return riesgoRepository.findByFaseIdOrderByCreadoEnDesc(faseId).stream()
				.map(RiesgoResponse::desde)
				.toList();
	}

	@Transactional
	public RiesgoResponse crear(Long faseId, RiesgoRequest request) {
		Fase fase = faseRepository.findById(faseId).orElseThrow(() -> new FaseNoEncontradaException(faseId));
		if (!"4.3".equals(fase.getCodigo())) {
			throw new CampoInvalidoException("faseId", "la matriz de riesgos es de la sub-fase 4.3");
		}
		faseService.registrarEdicion(faseId);
		validarCiclo(faseId, request.cicloId());
		Riesgo r = new Riesgo();
		r.setFaseId(faseId);
		// Solo al crear: al editar, copiarCampos no la toca y el riesgo conserva su procedencia.
		r.setSugeridoPorIa(Boolean.TRUE.equals(request.sugeridoPorIa()));
		r.setSinRespaldoNormativo(r.isSugeridoPorIa() && Boolean.TRUE.equals(request.sinRespaldoNormativo()));
		r.setJustificacionAceptacion(
				JustificacionAceptacion.alCrear(r.isSugeridoPorIa(), request.justificacionAceptacion()));
		copiarCampos(r, request);
		riesgoRepository.saveAndFlush(r);
		// Releer: Postgres redondea actualizado_en a microsegundos, y la versión devuelta tiene que ser la que el
		// próximo PUT va a comparar (mismo motivo que en EntornoExternoService).
		entityManager.refresh(r);
		if (r.isSugeridoPorIa()) {
			actividadService.registrarEnFase(faseId, TipoActividad.SUGERENCIA_IA_ACEPTADA, "que", "RIESGO",
					"titulo", r.getDescripcion(), "justificacion", r.getJustificacionAceptacion(),
					"sinRespaldo", r.isSinRespaldoNormativo() ? true : null);
		}
		return RiesgoResponse.desde(r);
	}

	@Transactional
	public RiesgoResponse actualizar(Long riesgoId, RiesgoRequest request) {
		Riesgo r = obtenerRiesgo(riesgoId);
		faseService.registrarEdicion(r.getFaseId());
		if (request.version() != null && !Objects.equals(request.version(), r.getActualizadoEn())) {
			throw new OptimisticLockingFailureException(
					"La versión enviada para el riesgo " + riesgoId + " no coincide con la actual.");
		}
		validarCiclo(r.getFaseId(), request.cicloId());
		r.setJustificacionAceptacion(JustificacionAceptacion.alEditar(
				r.isSugeridoPorIa(), r.getJustificacionAceptacion(), request.justificacionAceptacion()));
		copiarCampos(r, request);
		riesgoRepository.saveAndFlush(r);
		entityManager.refresh(r);
		return RiesgoResponse.desde(r);
	}

	@Transactional
	public void eliminar(Long riesgoId) {
		Riesgo r = obtenerRiesgo(riesgoId);
		faseService.registrarEdicion(r.getFaseId());
		riesgoRepository.delete(r);
	}

	@Transactional(readOnly = true)
	public List<CeldaMapaCalor> mapaCalor(Long faseId) {
		return mapaCalor(faseId, null);
	}

	/** @param cicloId solo los riesgos de ese ciclo; null, todos */
	@Transactional(readOnly = true)
	public List<CeldaMapaCalor> mapaCalor(Long faseId, Long cicloId) {
		Map<String, Long> conteos = new HashMap<>();
		for (ConteoCelda c : riesgoRepository.contarPorCelda(faseId, cicloId)) {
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
		r.setCicloId(request.cicloId());
		r.setManejoRiesgo(request.manejoRiesgo());
		r.setImpacto(request.impacto());
		r.setProbabilidad(request.probabilidad());
		r.setEstrategiaControl(request.estrategiaControl());
		r.setComentarios(request.comentarios());
		r.setJustificacionNivel(request.justificacionNivel());
		r.setReferenciaNia(request.referenciaNia());
		r.setRiesgoControl(request.riesgoControl());
		r.setRiesgoDeteccion(request.riesgoDeteccion());
	}

	/** El ciclo tiene que ser del proyecto de la sub-fase: si no, se podría leer el nombre de un ciclo ajeno. */
	private void validarCiclo(Long faseId, Long cicloId) {
		if (cicloId == null) {
			return;
		}
		Long proyectoId = faseRepository.findById(faseId).map(f -> f.getProyectoId()).orElse(null);
		boolean delProyecto = cicloAuditoriaRepository.findById(cicloId)
				.map(c -> c.getProyectoId().equals(proyectoId))
				.orElse(false);
		if (!delProyecto) {
			throw new CampoInvalidoException("cicloId", "no es un ciclo de este proyecto");
		}
	}

	private Riesgo obtenerRiesgo(Long id) {
		return riesgoRepository.findById(id).orElseThrow(() -> new RiesgoNoEncontradoException(id));
	}
}
