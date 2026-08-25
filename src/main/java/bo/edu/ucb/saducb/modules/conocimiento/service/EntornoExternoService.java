package bo.edu.ucb.saducb.modules.conocimiento.service;

import bo.edu.ucb.saducb.modules.conocimiento.dto.CompetidorDto;
import bo.edu.ucb.saducb.modules.conocimiento.dto.EntornoExternoRequest;
import bo.edu.ucb.saducb.modules.conocimiento.dto.EntornoExternoResponse;
import bo.edu.ucb.saducb.modules.conocimiento.entity.EntornoExterno;
import bo.edu.ucb.saducb.modules.conocimiento.entity.EntornoExternoCompetidor;
import bo.edu.ucb.saducb.modules.conocimiento.repository.EntornoExternoCompetidorRepository;
import bo.edu.ucb.saducb.modules.conocimiento.repository.EntornoExternoRepository;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EntornoExternoService {

	private final EntornoExternoRepository entornoExternoRepository;
	private final EntornoExternoCompetidorRepository competidorRepository;
	private final FaseService faseService;

	public EntornoExternoService(
			EntornoExternoRepository entornoExternoRepository,
			EntornoExternoCompetidorRepository competidorRepository,
			FaseService faseService) {
		this.entornoExternoRepository = entornoExternoRepository;
		this.competidorRepository = competidorRepository;
		this.faseService = faseService;
	}

	@Transactional(readOnly = true)
	public EntornoExternoResponse obtener(Long faseId) {
		return entornoExternoRepository
				.findByFaseId(faseId)
				.map(entidad -> new EntornoExternoResponse(
						entidad.getSectorEconomico(),
						entidad.getMarcoRegulatorioEspecifico(),
						entidad.getFactoresEconomicosActuales(),
						competidorRepository.findByEntornoExternoIdOrderByOrden(entidad.getId()).stream()
								.map(c -> new CompetidorDto(c.getRazonSocial(), c.getOrden()))
								.toList()))
				.orElseGet(EntornoExternoResponse::vacio);
	}

	@Transactional
	public EntornoExternoResponse actualizar(Long faseId, EntornoExternoRequest request) {
		faseService.validarNoAprobada(faseId);

		EntornoExterno entidad = entornoExternoRepository.findByFaseId(faseId).orElseGet(() -> {
			EntornoExterno nueva = new EntornoExterno();
			nueva.setFaseId(faseId);
			return nueva;
		});
		entidad.setSectorEconomico(request.sectorEconomico());
		entidad.setMarcoRegulatorioEspecifico(request.marcoRegulatorioEspecifico());
		entidad.setFactoresEconomicosActuales(request.factoresEconomicosActuales());
		entidad = entornoExternoRepository.save(entidad);
		Long entornoExternoId = entidad.getId();

		competidorRepository.deleteByEntornoExternoId(entornoExternoId);
		List<CompetidorDto> competidores = request.competidores() == null ? List.of() : request.competidores();
		competidorRepository.saveAll(competidores.stream()
				.map(c -> new EntornoExternoCompetidor(entornoExternoId, c.razonSocial(), c.orden()))
				.toList());

		return new EntornoExternoResponse(
				entidad.getSectorEconomico(),
				entidad.getMarcoRegulatorioEspecifico(),
				entidad.getFactoresEconomicosActuales(),
				competidores);
	}
}
