package bo.edu.ucb.saducb.modules.conocimiento.service;

import bo.edu.ucb.saducb.modules.conocimiento.dto.NaturalezaEntidadRequest;
import bo.edu.ucb.saducb.modules.conocimiento.dto.NaturalezaEntidadResponse;
import bo.edu.ucb.saducb.modules.conocimiento.entity.NaturalezaEntidad;
import bo.edu.ucb.saducb.modules.conocimiento.repository.NaturalezaEntidadRepository;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.Objects;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NaturalezaEntidadService {

	private final NaturalezaEntidadRepository naturalezaEntidadRepository;
	private final FaseService faseService;

	@PersistenceContext
	private EntityManager entityManager;

	public NaturalezaEntidadService(NaturalezaEntidadRepository naturalezaEntidadRepository, FaseService faseService) {
		this.naturalezaEntidadRepository = naturalezaEntidadRepository;
		this.faseService = faseService;
	}

	@Transactional(readOnly = true)
	public NaturalezaEntidadResponse obtener(Long faseId) {
		return naturalezaEntidadRepository
				.findByFaseId(faseId)
				.map(e -> new NaturalezaEntidadResponse(
						e.getActividadPrincipal(),
						e.getEstructuraPropiedad(),
						e.getPrincipalesClientes(),
						e.getEntornoTi(),
						e.getPartesRelacionadas(),
						e.getActualizadoEn()))
				.orElseGet(NaturalezaEntidadResponse::vacio);
	}

	@Transactional
	public NaturalezaEntidadResponse actualizar(Long faseId, NaturalezaEntidadRequest request) {
		faseService.registrarEdicion(faseId);

		NaturalezaEntidad entidad = naturalezaEntidadRepository.findByFaseId(faseId).orElseGet(() -> {
			NaturalezaEntidad nueva = new NaturalezaEntidad();
			nueva.setFaseId(faseId);
			return nueva;
		});
		if (request.version() != null && !Objects.equals(request.version(), entidad.getActualizadoEn())) {
			throw new OptimisticLockingFailureException(
					"La versión enviada para la naturaleza de la entidad de la fase " + faseId + " no coincide con la actual.");
		}
		entidad.setActividadPrincipal(request.actividadPrincipal());
		entidad.setEstructuraPropiedad(request.estructuraPropiedad());
		entidad.setPrincipalesClientes(request.principalesClientes());
		entidad.setEntornoTi(request.entornoTi());
		entidad.setPartesRelacionadas(request.partesRelacionadas());
		entidad = naturalezaEntidadRepository.saveAndFlush(entidad);
		entityManager.refresh(entidad);

		return new NaturalezaEntidadResponse(
				request.actividadPrincipal(),
				request.estructuraPropiedad(),
				request.principalesClientes(),
				request.entornoTi(),
				request.partesRelacionadas(),
				entidad.getActualizadoEn());
	}
}
