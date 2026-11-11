package bo.edu.ucb.saducb.modules.evaluacion.service;

import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.common.exception.UsuarioNoEncontradoException;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoMiembroRepository;
import bo.edu.ucb.saducb.modules.evaluacion.dto.EvaluacionRequest;
import bo.edu.ucb.saducb.modules.evaluacion.dto.EvaluacionResponse;
import bo.edu.ucb.saducb.modules.evaluacion.dto.PuntajesRubrica;
import bo.edu.ucb.saducb.modules.evaluacion.entity.Evaluacion;
import bo.edu.ucb.saducb.modules.evaluacion.repository.EvaluacionRepository;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EvaluacionService {

	private final EvaluacionRepository evaluacionRepository;
	private final UsuarioRepository usuarioRepository;
	private final ProyectoMiembroRepository proyectoMiembroRepository;

	public EvaluacionService(
			EvaluacionRepository evaluacionRepository,
			UsuarioRepository usuarioRepository,
			ProyectoMiembroRepository proyectoMiembroRepository) {
		this.evaluacionRepository = evaluacionRepository;
		this.usuarioRepository = usuarioRepository;
		this.proyectoMiembroRepository = proyectoMiembroRepository;
	}

	@Transactional(readOnly = true)
	public List<EvaluacionResponse> listar(Long proyectoId) {
		return evaluacionRepository.findByProyectoIdOrderByCreadoEnDesc(proyectoId).stream()
				.map(EvaluacionResponse::desde)
				.toList();
	}

	@Transactional
	public EvaluacionResponse calificar(Long proyectoId, EvaluacionRequest request, Long evaluadoPorId) {
		if (!usuarioRepository.existsById(request.usuarioId())) {
			throw new UsuarioNoEncontradoException(request.usuarioId());
		}
		if (request.puntajes() == null && request.nota() == null) {
			throw new CampoInvalidoException("puntajes", "califica cada criterio de la rúbrica");
		}
		if (request.usuarioId().equals(evaluadoPorId)) {
			throw new CampoInvalidoException("usuarioId", "no puedes ponerte nota a ti mismo");
		}
		if (!proyectoMiembroRepository.existsByProyectoIdAndUsuarioId(proyectoId, request.usuarioId())) {
			throw new CampoInvalidoException("usuarioId", "no es miembro de este proyecto");
		}
		Evaluacion evaluacion = evaluacionRepository
				.findByProyectoIdAndUsuarioId(proyectoId, request.usuarioId())
				.orElseGet(() -> {
					Evaluacion nueva = new Evaluacion();
					nueva.setProyectoId(proyectoId);
					nueva.setUsuarioId(request.usuarioId());
					return nueva;
				});
		evaluacion.setEvaluadoPor(evaluadoPorId);
		PuntajesRubrica p = request.puntajes();
		evaluacion.setNota(p == null ? request.nota() : p.total());
		evaluacion.setPuntajeConocimiento(p == null ? null : p.conocimiento());
		evaluacion.setPuntajePapeles(p == null ? null : p.papeles());
		evaluacion.setPuntajeEquipo(p == null ? null : p.equipo());
		evaluacion.setPuntajePlazos(p == null ? null : p.plazos());
		evaluacion.setComentario(request.comentario());
		evaluacionRepository.save(evaluacion);
		return EvaluacionResponse.desde(evaluacion);
	}
}
