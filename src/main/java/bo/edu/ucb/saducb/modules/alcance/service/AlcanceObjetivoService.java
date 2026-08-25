package bo.edu.ucb.saducb.modules.alcance.service;

import bo.edu.ucb.saducb.modules.alcance.dto.AlcanceObjetivoRequest;
import bo.edu.ucb.saducb.modules.alcance.dto.AlcanceObjetivoResponse;
import bo.edu.ucb.saducb.modules.alcance.dto.MiembroEquipoDto;
import bo.edu.ucb.saducb.modules.alcance.entity.AlcanceObjetivo;
import bo.edu.ucb.saducb.modules.alcance.entity.EquipoEncargo;
import bo.edu.ucb.saducb.modules.alcance.repository.AlcanceObjetivoRepository;
import bo.edu.ucb.saducb.modules.alcance.repository.EquipoEncargoRepository;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AlcanceObjetivoService {

	private final AlcanceObjetivoRepository alcanceObjetivoRepository;
	private final EquipoEncargoRepository equipoEncargoRepository;
	private final FaseService faseService;

	public AlcanceObjetivoService(
			AlcanceObjetivoRepository alcanceObjetivoRepository,
			EquipoEncargoRepository equipoEncargoRepository,
			FaseService faseService) {
		this.alcanceObjetivoRepository = alcanceObjetivoRepository;
		this.equipoEncargoRepository = equipoEncargoRepository;
		this.faseService = faseService;
	}

	@Transactional(readOnly = true)
	public AlcanceObjetivoResponse obtener(Long faseId) {
		return alcanceObjetivoRepository
				.findByFaseId(faseId)
				.map(entidad -> new AlcanceObjetivoResponse(
						entidad.getObjetivoPrincipal(),
						entidad.getObjetivosEspecificos(),
						entidad.getAlcanceTrabajo(),
						equipoEncargoRepository.findByAlcanceObjetivoIdOrderByOrden(entidad.getId()).stream()
								.map(m -> new MiembroEquipoDto(m.getNombre(), m.getCargo(), m.getResponsabilidad(), m.getOrden()))
								.toList()))
				.orElseGet(AlcanceObjetivoResponse::vacio);
	}

	@Transactional
	public AlcanceObjetivoResponse actualizar(Long faseId, AlcanceObjetivoRequest request) {
		faseService.validarNoAprobada(faseId);

		AlcanceObjetivo entidad = alcanceObjetivoRepository.findByFaseId(faseId).orElseGet(() -> {
			AlcanceObjetivo nueva = new AlcanceObjetivo();
			nueva.setFaseId(faseId);
			return nueva;
		});
		entidad.setObjetivoPrincipal(request.objetivoPrincipal());
		entidad.setObjetivosEspecificos(request.objetivosEspecificos());
		entidad.setAlcanceTrabajo(request.alcanceTrabajo());
		entidad = alcanceObjetivoRepository.save(entidad);
		Long alcanceObjetivoId = entidad.getId();

		equipoEncargoRepository.deleteByAlcanceObjetivoId(alcanceObjetivoId);
		List<MiembroEquipoDto> equipo = request.equipo() == null ? List.of() : request.equipo();
		equipoEncargoRepository.saveAll(equipo.stream()
				.map(m -> new EquipoEncargo(alcanceObjetivoId, m.nombre(), m.cargo(), m.responsabilidad(), m.orden()))
				.toList());

		return new AlcanceObjetivoResponse(
				entidad.getObjetivoPrincipal(), entidad.getObjetivosEspecificos(), entidad.getAlcanceTrabajo(), equipo);
	}
}
