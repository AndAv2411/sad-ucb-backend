package bo.edu.ucb.saducb.modules.evaluacion.service;

import bo.edu.ucb.saducb.modules.evaluacion.dto.EvaluacionRequest;
import bo.edu.ucb.saducb.modules.evaluacion.dto.EvaluacionResponse;
import bo.edu.ucb.saducb.modules.evaluacion.entity.Evaluacion;
import bo.edu.ucb.saducb.modules.evaluacion.repository.EvaluacionRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EvaluacionService {

	private final EvaluacionRepository evaluacionRepository;

	public EvaluacionService(EvaluacionRepository evaluacionRepository) {
		this.evaluacionRepository = evaluacionRepository;
	}

	@Transactional(readOnly = true)
	public List<EvaluacionResponse> listar(Long proyectoId) {
		return evaluacionRepository.findByProyectoIdOrderByCreadoEnDesc(proyectoId).stream()
				.map(EvaluacionResponse::desde)
				.toList();
	}

	@Transactional
	public EvaluacionResponse calificar(Long proyectoId, EvaluacionRequest request, Long evaluadoPorId) {
		Evaluacion evaluacion = evaluacionRepository
				.findByProyectoIdAndUsuarioId(proyectoId, request.usuarioId())
				.orElseGet(() -> {
					Evaluacion nueva = new Evaluacion();
					nueva.setProyectoId(proyectoId);
					nueva.setUsuarioId(request.usuarioId());
					return nueva;
				});
		evaluacion.setEvaluadoPor(evaluadoPorId);
		evaluacion.setNota(request.nota());
		evaluacion.setComentario(request.comentario());
		evaluacionRepository.save(evaluacion);
		return EvaluacionResponse.desde(evaluacion);
	}
}
