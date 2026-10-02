package bo.edu.ucb.saducb.modules.alcance.service;

import bo.edu.ucb.saducb.modules.alcance.dto.AlcanceObjetivoRequest;
import bo.edu.ucb.saducb.modules.alcance.dto.AlcanceObjetivoResponse;
import bo.edu.ucb.saducb.modules.alcance.dto.MiembroEquipoDto;
import bo.edu.ucb.saducb.modules.alcance.entity.AlcanceObjetivo;
import bo.edu.ucb.saducb.modules.alcance.entity.EquipoEncargo;
import bo.edu.ucb.saducb.modules.alcance.repository.AlcanceObjetivoRepository;
import bo.edu.ucb.saducb.modules.alcance.repository.EquipoEncargoRepository;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import java.util.Objects;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AlcanceObjetivoService {

	private final AlcanceObjetivoRepository alcanceObjetivoRepository;
	private final EquipoEncargoRepository equipoEncargoRepository;
	private final FaseService faseService;

	@PersistenceContext
	private EntityManager entityManager;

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
						entidad.getEnfoqueAuditoria(),
						equipoEncargoRepository.findByAlcanceObjetivoIdOrderByOrden(entidad.getId()).stream()
								.map(m -> new MiembroEquipoDto(m.getNombre(), m.getCargo(), m.getResponsabilidad(), m.getOrden()))
								.toList(),
						entidad.getActualizadoEn()))
				.orElseGet(AlcanceObjetivoResponse::vacio);
	}

	@Transactional
	public AlcanceObjetivoResponse actualizar(Long faseId, AlcanceObjetivoRequest request) {
		faseService.registrarEdicion(faseId);

		AlcanceObjetivo entidad = alcanceObjetivoRepository.findByFaseId(faseId).orElseGet(() -> {
			AlcanceObjetivo nueva = new AlcanceObjetivo();
			nueva.setFaseId(faseId);
			return nueva;
		});
		if (request.version() != null && !Objects.equals(request.version(), entidad.getActualizadoEn())) {
			throw new OptimisticLockingFailureException(
					"La versión enviada para el alcance y objetivos de la fase " + faseId + " no coincide con la actual.");
		}
		entidad.setObjetivoPrincipal(request.objetivoPrincipal());
		entidad.setObjetivosEspecificos(request.objetivosEspecificos());
		entidad.setAlcanceTrabajo(request.alcanceTrabajo());
		entidad.setEnfoqueAuditoria(request.enfoqueAuditoria());
		entidad = alcanceObjetivoRepository.saveAndFlush(entidad);
		entityManager.refresh(entidad);
		Long alcanceObjetivoId = entidad.getId();

		equipoEncargoRepository.deleteByAlcanceObjetivoId(alcanceObjetivoId);
		List<MiembroEquipoDto> equipo = request.equipo() == null ? List.of() : request.equipo();
		equipoEncargoRepository.saveAll(equipo.stream()
				.map(m -> new EquipoEncargo(alcanceObjetivoId, m.nombre(), m.cargo(), m.responsabilidad(), m.orden()))
				.toList());

		return new AlcanceObjetivoResponse(
				entidad.getObjetivoPrincipal(),
				entidad.getObjetivosEspecificos(),
				entidad.getAlcanceTrabajo(),
				entidad.getEnfoqueAuditoria(),
				equipo,
				entidad.getActualizadoEn());
	}
}
