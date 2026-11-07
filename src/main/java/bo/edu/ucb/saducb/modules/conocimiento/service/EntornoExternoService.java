package bo.edu.ucb.saducb.modules.conocimiento.service;

import bo.edu.ucb.saducb.modules.conocimiento.dto.CompetidorDto;
import bo.edu.ucb.saducb.modules.conocimiento.dto.EntornoExternoRequest;
import bo.edu.ucb.saducb.modules.conocimiento.dto.EntornoExternoResponse;
import bo.edu.ucb.saducb.modules.conocimiento.entity.EntornoExterno;
import bo.edu.ucb.saducb.modules.conocimiento.entity.EntornoExternoCompetidor;
import bo.edu.ucb.saducb.modules.conocimiento.repository.EntornoExternoCompetidorRepository;
import bo.edu.ucb.saducb.modules.conocimiento.repository.EntornoExternoRepository;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import java.util.Objects;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EntornoExternoService {

	private final EntornoExternoRepository entornoExternoRepository;
	private final EntornoExternoCompetidorRepository competidorRepository;
	private final FaseService faseService;

	@PersistenceContext
	private EntityManager entityManager;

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
						entidad.getMarcoRegulatorio(),
						entidad.getMarcoNormativo(),
						entidad.getFactoresEconomicosActuales(),
						entidad.getObjetivosEstrategias(),
						entidad.getCumplimientoLeyes(),
						competidorRepository.findByEntornoExternoIdOrderByOrden(entidad.getId()).stream()
								.map(c -> new CompetidorDto(c.getRazonSocial(), c.getOrden()))
								.toList(),
						entidad.getActualizadoEn()))
				.orElseGet(EntornoExternoResponse::vacio);
	}

	@Transactional
	public EntornoExternoResponse actualizar(Long faseId, EntornoExternoRequest request) {
		faseService.registrarEdicion(faseId);

		EntornoExterno entidad = entornoExternoRepository.findByFaseId(faseId).orElseGet(() -> {
			EntornoExterno nueva = new EntornoExterno();
			nueva.setFaseId(faseId);
			return nueva;
		});
		if (request.version() != null && !Objects.equals(request.version(), entidad.getActualizadoEn())) {
			throw new OptimisticLockingFailureException(
					"La versión enviada para el entorno externo de la fase " + faseId + " no coincide con la actual.");
		}
		entidad.setSectorEconomico(request.sectorEconomico());
		entidad.setMarcoRegulatorio(request.marcoRegulatorio());
		entidad.setMarcoNormativo(request.marcoNormativo());
		entidad.setFactoresEconomicosActuales(request.factoresEconomicosActuales());
		entidad.setObjetivosEstrategias(request.objetivosEstrategias());
		entidad.setCumplimientoLeyes(request.cumplimientoLeyes());
		entidad = entornoExternoRepository.saveAndFlush(entidad);
		// Postgres redondea actualizado_en a microsegundos; releer desde la fila real evita que la
		// version devuelta (con la precision original del reloj de la JVM) no coincida despues con la
		// que un proximo request va a comparar.
		entityManager.refresh(entidad);
		Long entornoExternoId = entidad.getId();

		competidorRepository.deleteByEntornoExternoId(entornoExternoId);
		List<CompetidorDto> competidores = request.competidores() == null ? List.of() : request.competidores();
		competidorRepository.saveAll(competidores.stream()
				.map(c -> new EntornoExternoCompetidor(entornoExternoId, c.razonSocial(), c.orden()))
				.toList());

		return new EntornoExternoResponse(
				entidad.getSectorEconomico(),
				entidad.getMarcoRegulatorio(),
				entidad.getMarcoNormativo(),
				entidad.getFactoresEconomicosActuales(),
				entidad.getObjetivosEstrategias(),
				entidad.getCumplimientoLeyes(),
				competidores,
				entidad.getActualizadoEn());
	}
}
