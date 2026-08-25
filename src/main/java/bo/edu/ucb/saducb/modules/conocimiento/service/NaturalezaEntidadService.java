package bo.edu.ucb.saducb.modules.conocimiento.service;

import bo.edu.ucb.saducb.modules.conocimiento.dto.NaturalezaEntidadRequest;
import bo.edu.ucb.saducb.modules.conocimiento.dto.NaturalezaEntidadResponse;
import bo.edu.ucb.saducb.modules.conocimiento.entity.NaturalezaEntidad;
import bo.edu.ucb.saducb.modules.conocimiento.repository.NaturalezaEntidadRepository;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NaturalezaEntidadService {

	private final NaturalezaEntidadRepository naturalezaEntidadRepository;
	private final FaseService faseService;

	public NaturalezaEntidadService(NaturalezaEntidadRepository naturalezaEntidadRepository, FaseService faseService) {
		this.naturalezaEntidadRepository = naturalezaEntidadRepository;
		this.faseService = faseService;
	}

	@Transactional(readOnly = true)
	public NaturalezaEntidadResponse obtener(Long faseId) {
		return naturalezaEntidadRepository
				.findByFaseId(faseId)
				.map(e -> new NaturalezaEntidadResponse(
						e.getActividadPrincipal(), e.getEstructuraPropiedad(), e.getPrincipalesClientes()))
				.orElseGet(NaturalezaEntidadResponse::vacio);
	}

	@Transactional
	public NaturalezaEntidadResponse actualizar(Long faseId, NaturalezaEntidadRequest request) {
		faseService.validarNoAprobada(faseId);

		NaturalezaEntidad entidad = naturalezaEntidadRepository.findByFaseId(faseId).orElseGet(() -> {
			NaturalezaEntidad nueva = new NaturalezaEntidad();
			nueva.setFaseId(faseId);
			return nueva;
		});
		entidad.setActividadPrincipal(request.actividadPrincipal());
		entidad.setEstructuraPropiedad(request.estructuraPropiedad());
		entidad.setPrincipalesClientes(request.principalesClientes());
		naturalezaEntidadRepository.save(entidad);

		return new NaturalezaEntidadResponse(
				request.actividadPrincipal(), request.estructuraPropiedad(), request.principalesClientes());
	}
}
