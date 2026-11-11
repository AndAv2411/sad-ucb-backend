package bo.edu.ucb.saducb.modules.riesgo.service;

import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.common.exception.FaseNoEncontradaException;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.modules.riesgo.dto.EvaluacionFraudeRequest;
import bo.edu.ucb.saducb.modules.riesgo.dto.EvaluacionFraudeResponse;
import bo.edu.ucb.saducb.modules.riesgo.entity.EvaluacionFraude;
import bo.edu.ucb.saducb.modules.riesgo.entity.FactorFraude;
import bo.edu.ucb.saducb.modules.riesgo.entity.RespuestaFactor;
import bo.edu.ucb.saducb.modules.riesgo.repository.EvaluacionFraudeRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Factores de riesgo de fraude de la NIA 240 en la sub-fase 4.3 (V72). Guardar cuenta como edición de la sub-fase:
 * la pasa a «En proceso» y queda bloqueado desde «Revisado», como la matriz de riesgos.
 */
@Service
public class EvaluacionFraudeService {

	static final String CODIGO_FASE = "4.3";

	private final EvaluacionFraudeRepository repository;
	private final FaseRepository faseRepository;
	private final FaseService faseService;

	@PersistenceContext
	private EntityManager entityManager;

	public EvaluacionFraudeService(
			EvaluacionFraudeRepository repository, FaseRepository faseRepository, FaseService faseService) {
		this.repository = repository;
		this.faseRepository = faseRepository;
		this.faseService = faseService;
	}

	@Transactional(readOnly = true)
	public EvaluacionFraudeResponse obtener(Long faseId) {
		exigirLa43(faseId);
		return responder(repository.findByFaseId(faseId).orElse(null));
	}

	@Transactional
	public EvaluacionFraudeResponse guardar(Long faseId, EvaluacionFraudeRequest request) {
		exigirLa43(faseId);
		faseService.registrarEdicion(faseId);

		Map<String, Map<String, String>> respuestas = new HashMap<>();
		for (EvaluacionFraudeRequest.Respuesta r : request.respuestas()) {
			FactorFraude factor = Arrays.stream(FactorFraude.values())
					.filter(f -> f.name().equals(r.codigo()))
					.findFirst()
					.orElseThrow(() -> new CampoInvalidoException("respuestas", "el factor " + r.codigo() + " no existe"));
			if (respuestas.containsKey(factor.name())) {
				throw new CampoInvalidoException("respuestas", "el factor " + factor.name() + " está repetido");
			}
			String observacion = sinBlancos(r.observacion());
			if (r.respuesta() == null && observacion == null) {
				continue;
			}
			Map<String, String> valor = new HashMap<>();
			if (r.respuesta() != null) {
				valor.put("respuesta", r.respuesta().name());
			}
			if (observacion != null) {
				valor.put("observacion", observacion);
			}
			respuestas.put(factor.name(), valor);
		}

		EvaluacionFraude e = repository.findByFaseId(faseId).orElseGet(() -> {
			EvaluacionFraude nueva = new EvaluacionFraude();
			nueva.setFaseId(faseId);
			return nueva;
		});
		if (request.version() != null
				&& (e.getActualizadoEn() == null || !request.version().isEqual(e.getActualizadoEn()))) {
			throw new OptimisticLockingFailureException(
					"La versión enviada para los factores de fraude de la fase " + faseId + " no coincide con la actual.");
		}
		e.setRespuestas(respuestas);
		e.setConclusion(sinBlancos(request.conclusion()));
		repository.saveAndFlush(e);
		// Releer: Postgres redondea actualizado_en a microsegundos, y la versión devuelta tiene que ser la que el
		// próximo PUT va a comparar (mismo motivo que en RiesgoService).
		entityManager.refresh(e);
		return responder(e);
	}

	/** Los factores marcados «Sí», en el orden del catálogo, con su observación: para el MPA. */
	@Transactional(readOnly = true)
	public List<EvaluacionFraudeResponse.Factor> presentes(Long faseId) {
		return responder(repository.findByFaseId(faseId).orElse(null)).factores().stream()
				.filter(f -> f.respuesta() == RespuestaFactor.SI)
				.toList();
	}

	private void exigirLa43(Long faseId) {
		Fase fase = faseRepository.findById(faseId).orElseThrow(() -> new FaseNoEncontradaException(faseId));
		if (!CODIGO_FASE.equals(fase.getCodigo())) {
			throw new CampoInvalidoException("faseId", "los factores de riesgo de fraude son de la sub-fase 4.3");
		}
	}

	private static EvaluacionFraudeResponse responder(EvaluacionFraude e) {
		Map<String, Map<String, String>> guardadas = e == null ? Map.of() : e.getRespuestas();
		Map<String, EvaluacionFraudeResponse.Factor> factores = new LinkedHashMap<>();
		for (FactorFraude f : FactorFraude.values()) {
			Map<String, String> r = guardadas.getOrDefault(f.name(), Map.of());
			factores.put(f.name(), new EvaluacionFraudeResponse.Factor(
					f.name(),
					f.grupo().name(),
					f.grupo().nombre(),
					f.texto(),
					r.get("respuesta") == null ? null : RespuestaFactor.valueOf(r.get("respuesta")),
					r.get("observacion")));
		}
		return new EvaluacionFraudeResponse(
				List.copyOf(factores.values()),
				e == null ? null : e.getConclusion(),
				e == null ? null : e.getActualizadoEn());
	}

	private static String sinBlancos(String texto) {
		return texto == null || texto.isBlank() ? null : texto.strip();
	}
}
