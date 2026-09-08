package bo.edu.ucb.saducb.modules.alcance.service;

import bo.edu.ucb.saducb.common.exception.EntregableDuplicadoException;
import bo.edu.ucb.saducb.modules.alcance.dto.SucursalDto;
import bo.edu.ucb.saducb.modules.alcance.dto.TiempoRecursoRequest;
import bo.edu.ucb.saducb.modules.alcance.dto.TiempoRecursoResponse;
import bo.edu.ucb.saducb.modules.alcance.entity.TiempoRecurso;
import bo.edu.ucb.saducb.modules.alcance.entity.TiempoRecursoEntregable;
import bo.edu.ucb.saducb.modules.alcance.entity.TiempoRecursoSucursal;
import bo.edu.ucb.saducb.modules.alcance.entity.TipoEntregable;
import bo.edu.ucb.saducb.modules.alcance.repository.TiempoRecursoEntregableRepository;
import bo.edu.ucb.saducb.modules.alcance.repository.TiempoRecursoRepository;
import bo.edu.ucb.saducb.modules.alcance.repository.TiempoRecursoSucursalRepository;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TiempoRecursoService {

	private final TiempoRecursoRepository tiempoRecursoRepository;
	private final TiempoRecursoSucursalRepository sucursalRepository;
	private final TiempoRecursoEntregableRepository entregableRepository;
	private final FaseService faseService;

	@PersistenceContext
	private EntityManager entityManager;

	public TiempoRecursoService(
			TiempoRecursoRepository tiempoRecursoRepository,
			TiempoRecursoSucursalRepository sucursalRepository,
			TiempoRecursoEntregableRepository entregableRepository,
			FaseService faseService) {
		this.tiempoRecursoRepository = tiempoRecursoRepository;
		this.sucursalRepository = sucursalRepository;
		this.entregableRepository = entregableRepository;
		this.faseService = faseService;
	}

	@Transactional(readOnly = true)
	public TiempoRecursoResponse obtener(Long faseId) {
		return tiempoRecursoRepository
				.findByFaseId(faseId)
				.map(entidad -> new TiempoRecursoResponse(
						entidad.getPresupuesto(),
						entidad.getMoneda(),
						entidad.getFechaInicio(),
						entidad.getFechaFin(),
						entidad.getFechaTrabajoCampoInicio(),
						entidad.getFechaTrabajoCampoFin(),
						entidad.getFechaReunionCierreGerencia(),
						sucursalRepository.findByTiempoRecursoIdOrderByOrden(entidad.getId()).stream()
								.map(s -> new SucursalDto(s.getNombreSucursal(), s.getOrden()))
								.toList(),
						entregableRepository.findByTiempoRecursoId(entidad.getId()).stream()
								.map(TiempoRecursoEntregable::getTipoEntregable)
								.toList(),
						entidad.getActualizadoEn()))
				.orElseGet(TiempoRecursoResponse::vacio);
	}

	@Transactional
	public TiempoRecursoResponse actualizar(Long faseId, TiempoRecursoRequest request) {
		faseService.validarNoAprobada(faseId);
		List<TipoEntregable> entregablesSolicitados = request.entregables() == null ? List.of() : request.entregables();
		validarSinDuplicados(entregablesSolicitados);

		TiempoRecurso entidad = tiempoRecursoRepository.findByFaseId(faseId).orElseGet(() -> {
			TiempoRecurso nueva = new TiempoRecurso();
			nueva.setFaseId(faseId);
			return nueva;
		});
		if (request.version() != null && !Objects.equals(request.version(), entidad.getActualizadoEn())) {
			throw new OptimisticLockingFailureException(
					"La versión enviada para el tiempo y recursos de la fase " + faseId + " no coincide con la actual.");
		}
		entidad.setPresupuesto(request.presupuesto());
		entidad.setMoneda(request.moneda());
		entidad.setFechaInicio(request.fechaInicio());
		entidad.setFechaFin(request.fechaFin());
		entidad.setFechaTrabajoCampoInicio(request.fechaTrabajoCampoInicio());
		entidad.setFechaTrabajoCampoFin(request.fechaTrabajoCampoFin());
		entidad.setFechaReunionCierreGerencia(request.fechaReunionCierreGerencia());
		entidad = tiempoRecursoRepository.saveAndFlush(entidad);
		entityManager.refresh(entidad);
		Long tiempoRecursoId = entidad.getId();

		sucursalRepository.deleteByTiempoRecursoId(tiempoRecursoId);
		List<SucursalDto> sucursales = request.sucursales() == null ? List.of() : request.sucursales();
		sucursalRepository.saveAll(sucursales.stream()
				.map(s -> new TiempoRecursoSucursal(tiempoRecursoId, s.nombreSucursal(), s.orden()))
				.toList());

		entregableRepository.deleteByTiempoRecursoId(tiempoRecursoId);
		entregableRepository.saveAll(entregablesSolicitados.stream()
				.map(tipo -> new TiempoRecursoEntregable(tiempoRecursoId, tipo))
				.toList());

		return new TiempoRecursoResponse(
				entidad.getPresupuesto(),
				entidad.getMoneda(),
				entidad.getFechaInicio(),
				entidad.getFechaFin(),
				entidad.getFechaTrabajoCampoInicio(),
				entidad.getFechaTrabajoCampoFin(),
				entidad.getFechaReunionCierreGerencia(),
				sucursales,
				entregablesSolicitados,
				entidad.getActualizadoEn());
	}

	private void validarSinDuplicados(List<TipoEntregable> entregables) {
		Set<TipoEntregable> vistos = new HashSet<>();
		for (TipoEntregable tipo : entregables) {
			if (!vistos.add(tipo)) {
				throw new EntregableDuplicadoException(tipo.name());
			}
		}
	}
}
