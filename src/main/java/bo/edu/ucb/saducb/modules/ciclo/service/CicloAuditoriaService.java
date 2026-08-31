package bo.edu.ucb.saducb.modules.ciclo.service;

import bo.edu.ucb.saducb.common.exception.CicloAuditoriaNoEncontradoException;
import bo.edu.ucb.saducb.common.exception.CicloAuditoriaYaExisteException;
import bo.edu.ucb.saducb.modules.ciclo.dto.CicloAuditoriaRequest;
import bo.edu.ucb.saducb.modules.ciclo.dto.CicloAuditoriaResponse;
import bo.edu.ucb.saducb.modules.ciclo.entity.CicloAuditoria;
import bo.edu.ucb.saducb.modules.ciclo.repository.CicloAuditoriaRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CicloAuditoriaService {

	private final CicloAuditoriaRepository cicloAuditoriaRepository;

	public CicloAuditoriaService(CicloAuditoriaRepository cicloAuditoriaRepository) {
		this.cicloAuditoriaRepository = cicloAuditoriaRepository;
	}

	@Transactional(readOnly = true)
	public List<CicloAuditoriaResponse> listar(Long proyectoId) {
		return cicloAuditoriaRepository.findByProyectoIdOrderByNombreAsc(proyectoId).stream()
				.map(CicloAuditoriaResponse::desde)
				.toList();
	}

	@Transactional
	public CicloAuditoriaResponse crear(Long proyectoId, CicloAuditoriaRequest request) {
		if (cicloAuditoriaRepository.existsByProyectoIdAndNombre(proyectoId, request.nombre())) {
			throw new CicloAuditoriaYaExisteException(request.nombre(), proyectoId);
		}
		CicloAuditoria c = new CicloAuditoria();
		c.setProyectoId(proyectoId);
		copiarCampos(c, request);
		cicloAuditoriaRepository.save(c);
		return CicloAuditoriaResponse.desde(c);
	}

	@Transactional
	public CicloAuditoriaResponse actualizar(Long cicloId, CicloAuditoriaRequest request) {
		CicloAuditoria c = obtenerCiclo(cicloId);
		if (!c.getNombre().equals(request.nombre())
				&& cicloAuditoriaRepository.existsByProyectoIdAndNombre(c.getProyectoId(), request.nombre())) {
			throw new CicloAuditoriaYaExisteException(request.nombre(), c.getProyectoId());
		}
		copiarCampos(c, request);
		cicloAuditoriaRepository.save(c);
		return CicloAuditoriaResponse.desde(c);
	}

	@Transactional
	public void eliminar(Long cicloId) {
		cicloAuditoriaRepository.delete(obtenerCiclo(cicloId));
	}

	private void copiarCampos(CicloAuditoria c, CicloAuditoriaRequest request) {
		c.setNombre(request.nombre());
		c.setDescripcion(request.descripcion());
	}

	private CicloAuditoria obtenerCiclo(Long id) {
		return cicloAuditoriaRepository.findById(id).orElseThrow(() -> new CicloAuditoriaNoEncontradoException(id));
	}
}
