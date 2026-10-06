package bo.edu.ucb.saducb.modules.ciclo.service;

import bo.edu.ucb.saducb.common.NombreComparable;
import bo.edu.ucb.saducb.common.exception.CicloAuditoriaNoEncontradoException;
import bo.edu.ucb.saducb.common.exception.CicloAuditoriaYaExisteException;
import bo.edu.ucb.saducb.common.exception.CicloConPreguntasException;
import bo.edu.ucb.saducb.modules.ciclo.dto.CicloAuditoriaRequest;
import bo.edu.ucb.saducb.modules.ciclo.dto.CicloAuditoriaResponse;
import bo.edu.ucb.saducb.modules.ciclo.entity.CicloAuditoria;
import bo.edu.ucb.saducb.modules.ciclo.repository.CicloAuditoriaRepository;
import bo.edu.ucb.saducb.modules.cuestionario.repository.PreguntaCuestionarioRepository;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.fase.entity.EstadoFase;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CicloAuditoriaService {

	private final CicloAuditoriaRepository cicloAuditoriaRepository;
	private final PreguntaCuestionarioRepository preguntaCuestionarioRepository;
	private final FaseRepository faseRepository;

	public CicloAuditoriaService(
			CicloAuditoriaRepository cicloAuditoriaRepository,
			PreguntaCuestionarioRepository preguntaCuestionarioRepository,
			FaseRepository faseRepository) {
		this.cicloAuditoriaRepository = cicloAuditoriaRepository;
		this.preguntaCuestionarioRepository = preguntaCuestionarioRepository;
		this.faseRepository = faseRepository;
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

	/**
	 * Borrar un ciclo borra en cascada sus preguntas del cuestionario de la 3.1 (V48). Por eso, si tiene preguntas y la
	 * 3.1 está revisada o aprobada, no se puede: cambiaría lo que se revisó (409 «Ciclo en uso», que nombra la 3.1
	 * porque se puede pedir desde la 3.2). Los archivos no se borran: quedan sin ciclo, como siempre.
	 */
	@Transactional
	public void eliminar(Long cicloId) {
		CicloAuditoria ciclo = obtenerCiclo(cicloId);
		if (preguntaCuestionarioRepository.countByCicloId(cicloId) > 0) {
			faseRepository.findByProyectoIdOrderByOrden(ciclo.getProyectoId()).stream()
					.filter(f -> "3.1".equals(f.getCodigo()))
					.filter(f -> f.getEstado() == EstadoFase.REVISADO || f.getEstado() == EstadoFase.APROBADO)
					.findFirst()
					.ifPresent(f -> {
						throw new CicloConPreguntasException(
								ciclo.getNombre(), f.getEstado() == EstadoFase.APROBADO ? "aprobada" : "revisada");
					});
		}
		cicloAuditoriaRepository.delete(ciclo);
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
