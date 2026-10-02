package bo.edu.ucb.saducb.modules.ciclo.service;

import bo.edu.ucb.saducb.common.NombreComparable;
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
		validarNombreLibre(proyectoId, request.nombre(), null);
		CicloAuditoria c = new CicloAuditoria();
		c.setProyectoId(proyectoId);
		copiarCampos(c, request);
		cicloAuditoriaRepository.save(c);
		return CicloAuditoriaResponse.desde(c);
	}

	@Transactional
	public CicloAuditoriaResponse actualizar(Long cicloId, CicloAuditoriaRequest request) {
		CicloAuditoria c = obtenerCiclo(cicloId);
		validarNombreLibre(c.getProyectoId(), request.nombre(), c.getId());
		copiarCampos(c, request);
		cicloAuditoriaRepository.save(c);
		return CicloAuditoriaResponse.desde(c);
	}

	@Transactional
	public void eliminar(Long cicloId) {
		cicloAuditoriaRepository.delete(obtenerCiclo(cicloId));
	}

	/**
	 * Que no haya otro ciclo del proyecto con el mismo nombre, sin contar mayúsculas, tildes ni espacios (2026-10-01):
	 * antes «Compras» y «compras » convivían. El mensaje nombra al que ya existe, tal como está escrito. Renombrar un
	 * ciclo a una variante de sí mismo («compras» → «Compras») está permitido.
	 */
	private void validarNombreLibre(Long proyectoId, String nombre, Long excepto) {
		String buscado = NombreComparable.de(nombre);
		for (CicloAuditoria otro : cicloAuditoriaRepository.findByProyectoIdOrderByNombreAsc(proyectoId)) {
			if (!otro.getId().equals(excepto) && NombreComparable.de(otro.getNombre()).equals(buscado)) {
				throw new CicloAuditoriaYaExisteException(otro.getNombre(), proyectoId);
			}
		}
	}

	private void copiarCampos(CicloAuditoria c, CicloAuditoriaRequest request) {
		c.setNombre(NombreComparable.limpio(request.nombre()));
		c.setDescripcion(request.descripcion());
	}

	private CicloAuditoria obtenerCiclo(Long id) {
		return cicloAuditoriaRepository.findById(id).orElseThrow(() -> new CicloAuditoriaNoEncontradoException(id));
	}
}
