package bo.edu.ucb.saducb.modules.alcance.service;

import bo.edu.ucb.saducb.common.FechasRazonables;
import bo.edu.ucb.saducb.common.exception.EntregableDuplicadoException;
import bo.edu.ucb.saducb.common.exception.FechasInvalidasException;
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
import java.time.LocalDate;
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
		faseService.registrarEdicion(faseId);
		List<TipoEntregable> entregablesSolicitados = request.entregables() == null ? List.of() : request.entregables();
		validarSinDuplicados(entregablesSolicitados);
		validarRangos(request);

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

	/**
	 * Los dos rangos de fechas de la pantalla no pueden ir para atrás (2026-09-22). Hasta esta fecha no se validaba
	 * nada acá: un fin anterior al inicio entraba y quedaba guardado, y el borrador del MPA lo imprimía tal cual.
	 *
	 * <p>Son solo esos dos pares. Encadenar más —que el trabajo de campo caiga dentro del encargo, que la reunión de
	 * cierre venga después— parece razonable, pero es una suposición sobre cómo trabaja cada equipo, y una regla que
	 * el sistema impone sin que nadie la haya pedido es un obstáculo, no una ayuda. Lo que no puede pasar, y es lo
	 * único que se valida, es que un rango termine antes de empezar.
	 *
	 * <p>Una fecha sola —inicio sin fin, o al revés— es válida: la pantalla se llena de a poco y guardar a medias es
	 * normal.
	 */
	private void validarRangos(TiempoRecursoRequest request) {
		validarRango(request.fechaInicio(), request.fechaFin(), "La fecha de fin no puede ser anterior a la de inicio.");
		validarRango(
				request.fechaTrabajoCampoInicio(),
				request.fechaTrabajoCampoFin(),
				"La fecha de fin del trabajo de campo no puede ser anterior a la de inicio.");
		// Techo, piso y duración máxima (2026-10-01): ver FechasRazonables.
		FechasRazonables.validarRango(
				"El encargo", "La fecha de inicio", request.fechaInicio(), "La fecha de fin", request.fechaFin());
		FechasRazonables.validarRango(
				"El trabajo de campo",
				"El inicio del trabajo de campo",
				request.fechaTrabajoCampoInicio(),
				"El fin del trabajo de campo",
				request.fechaTrabajoCampoFin());
		FechasRazonables.validar("La reunión de cierre", request.fechaReunionCierreGerencia());
	}

	private void validarRango(LocalDate inicio, LocalDate fin, String mensaje) {
		if (inicio != null && fin != null && fin.isBefore(inicio)) {
			throw new FechasInvalidasException(mensaje);
		}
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
