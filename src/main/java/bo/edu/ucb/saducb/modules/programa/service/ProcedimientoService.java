package bo.edu.ucb.saducb.modules.programa.service;

import bo.edu.ucb.saducb.common.NombreComparable;
import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.common.exception.FaseNoEncontradaException;
import bo.edu.ucb.saducb.common.exception.ProcedimientoNoEncontradoException;
import bo.edu.ucb.saducb.modules.actividad.entity.TipoActividad;
import bo.edu.ucb.saducb.modules.actividad.service.ActividadProyectoService;
import bo.edu.ucb.saducb.modules.ciclo.entity.CicloAuditoria;
import bo.edu.ucb.saducb.modules.ciclo.repository.CicloAuditoriaRepository;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.modules.programa.dto.ProcedimientoRequest;
import bo.edu.ucb.saducb.modules.programa.dto.ProcedimientoResponse;
import bo.edu.ucb.saducb.modules.programa.entity.ProcedimientoAuditoria;
import bo.edu.ucb.saducb.modules.programa.repository.ProcedimientoAuditoriaRepository;
import bo.edu.ucb.saducb.modules.riesgo.entity.Riesgo;
import bo.edu.ucb.saducb.modules.riesgo.repository.RiesgoRepository;
import bo.edu.ucb.saducb.shared.ia.JustificacionAceptacion;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * El programa de auditoría de la sub-fase 5.3 (Figura 35): un CRUD de procedimientos, como la matriz de 4.3. Cada
 * procedimiento responde, normalmente, a un riesgo evaluado en 4.3 (NIA 330).
 */
@Service
public class ProcedimientoService {

	public static final String CODIGO_FASE = "5.3";
	private static final String CODIGO_MATRIZ = "4.3";

	private final ProcedimientoAuditoriaRepository repository;
	private final FaseRepository faseRepository;
	private final FaseService faseService;
	private final RiesgoRepository riesgoRepository;
	private final CicloAuditoriaRepository cicloAuditoriaRepository;
	private final ActividadProyectoService actividadService;

	@PersistenceContext
	private EntityManager entityManager;

	public ProcedimientoService(
			ProcedimientoAuditoriaRepository repository,
			FaseRepository faseRepository,
			FaseService faseService,
			RiesgoRepository riesgoRepository,
			CicloAuditoriaRepository cicloAuditoriaRepository,
			ActividadProyectoService actividadService) {
		this.repository = repository;
		this.faseRepository = faseRepository;
		this.faseService = faseService;
		this.riesgoRepository = riesgoRepository;
		this.cicloAuditoriaRepository = cicloAuditoriaRepository;
		this.actividadService = actividadService;
	}

	@Transactional(readOnly = true)
	public List<ProcedimientoResponse> listar(Long faseId) {
		faseDelPrograma(faseId);
		return responder(repository.findByFaseIdOrderByCreadoEnAscIdAsc(faseId));
	}

	@Transactional
	public ProcedimientoResponse crear(Long faseId, ProcedimientoRequest request) {
		Fase fase = faseDelPrograma(faseId);
		faseService.registrarEdicion(faseId);
		validarVinculos(fase.getProyectoId(), request);
		ProcedimientoAuditoria p = new ProcedimientoAuditoria();
		p.setFaseId(faseId);
		// Solo al crear: al editar, copiarCampos no la toca y el procedimiento conserva su procedencia.
		p.setSugeridoPorIa(Boolean.TRUE.equals(request.sugeridoPorIa()));
		p.setSinRespaldoNormativo(p.isSugeridoPorIa() && Boolean.TRUE.equals(request.sinRespaldoNormativo()));
		p.setJustificacionAceptacion(
				JustificacionAceptacion.alCrear(p.isSugeridoPorIa(), request.justificacionAceptacion()));
		copiarCampos(p, request);
		repository.saveAndFlush(p);
		// Releer por el redondeo de actualizado_en a microsegundos (mismo motivo que en RiesgoService).
		entityManager.refresh(p);
		if (p.isSugeridoPorIa()) {
			actividadService.registrarEnFase(faseId, TipoActividad.SUGERENCIA_IA_ACEPTADA, "que", "PROCEDIMIENTO",
					"titulo", p.getProcedimiento(), "justificacion", p.getJustificacionAceptacion(),
					"sinRespaldo", p.isSinRespaldoNormativo() ? true : null);
		}
		return responder(List.of(p)).getFirst();
	}

	@Transactional
	public ProcedimientoResponse actualizar(Long id, ProcedimientoRequest request) {
		ProcedimientoAuditoria p = obtener(id);
		faseService.registrarEdicion(p.getFaseId());
		if (request.version() != null && !Objects.equals(request.version(), p.getActualizadoEn())) {
			throw new OptimisticLockingFailureException(
					"La versión enviada para el procedimiento " + id + " no coincide con la actual.");
		}
		validarVinculos(faseDelPrograma(p.getFaseId()).getProyectoId(), request);
		p.setJustificacionAceptacion(JustificacionAceptacion.alEditar(
				p.isSugeridoPorIa(), p.getJustificacionAceptacion(), request.justificacionAceptacion()));
		copiarCampos(p, request);
		repository.saveAndFlush(p);
		entityManager.refresh(p);
		return responder(List.of(p)).getFirst();
	}

	@Transactional
	public void eliminar(Long id) {
		ProcedimientoAuditoria p = obtener(id);
		faseService.registrarEdicion(p.getFaseId());
		repository.delete(p);
	}

	/** La fase, si es la 5.3. Cualquier otra sub-fase no tiene programa: 400. */
	Fase faseDelPrograma(Long faseId) {
		Fase fase = faseRepository.findById(faseId).orElseThrow(() -> new FaseNoEncontradaException(faseId));
		if (!CODIGO_FASE.equals(fase.getCodigo())) {
			throw new CampoInvalidoException("faseId", "el programa de auditoría es de la sub-fase 5.3");
		}
		return fase;
	}

	/**
	 * El ciclo o la cuenta, exactamente uno (V52). En blanco cuenta como sin cuenta. La base solo impide los dos a la
	 * vez: «ninguno» lo rechaza esto, al crear y al editar.
	 */
	private static void validarCicloOCuenta(ProcedimientoRequest request) {
		boolean conCuenta = vacioANull(request.cuenta()) != null;
		if (request.cicloId() == null && !conCuenta) {
			throw new CampoInvalidoException("cicloId", "elige el ciclo o escribe la cuenta del procedimiento");
		}
		if (request.cicloId() != null && conCuenta) {
			throw new CampoInvalidoException("cuenta", "va en un ciclo o en una cuenta, no en los dos");
		}
	}

	/**
	 * El riesgo y el ciclo tienen que ser del mismo proyecto (el responsable es texto desde V34). Sin esto, cualquiera que adivine un id podría colgar un
	 * procedimiento de un riesgo ajeno y leer su descripción en la respuesta.
	 */
	private void validarVinculos(Long proyectoId, ProcedimientoRequest request) {
		if (request.riesgoId() != null) {
			Riesgo riesgo = riesgoRepository.findById(request.riesgoId()).orElse(null);
			Fase faseDelRiesgo = riesgo == null ? null : faseRepository.findById(riesgo.getFaseId()).orElse(null);
			if (faseDelRiesgo == null
					|| !proyectoId.equals(faseDelRiesgo.getProyectoId())
					|| !CODIGO_MATRIZ.equals(faseDelRiesgo.getCodigo())) {
				throw new CampoInvalidoException("riesgoId", "no es un riesgo de la matriz de 4.3 de este proyecto");
			}
		}
		if (request.cicloId() != null) {
			boolean delProyecto = cicloAuditoriaRepository.findById(request.cicloId())
					.map(c -> proyectoId.equals(c.getProyectoId()))
					.orElse(false);
			if (!delProyecto) {
				throw new CampoInvalidoException("cicloId", "no es un ciclo de este proyecto");
			}
		}
		validarCicloOCuenta(request);
	}

	private static void copiarCampos(ProcedimientoAuditoria p, ProcedimientoRequest request) {
		p.setProcedimiento(request.procedimiento().strip());
		p.setRiesgoId(request.riesgoId());
		p.setCicloId(request.cicloId());
		p.setCuenta(NombreComparable.limpio(vacioANull(request.cuenta())));
		p.getAserciones().clear();
		if (request.aserciones() != null) {
			request.aserciones().stream().filter(Objects::nonNull).forEach(p.getAserciones()::add);
		}
		p.setResponsable(vacioANull(request.responsable()));
		p.setReferenciaPapelTrabajo(vacioANull(request.referenciaPapelTrabajo()));
		p.setReferenciaNia(vacioANull(request.referenciaNia()));
	}

	/** Resuelve los nombres de una tanda con dos consultas, no dos por fila. */
	private List<ProcedimientoResponse> responder(List<ProcedimientoAuditoria> procedimientos) {
		Map<Long, String> riesgos = porId(riesgoRepository.findAllById(ids(procedimientos, ProcedimientoAuditoria::getRiesgoId)),
				Riesgo::getId, Riesgo::getDescripcion);
		Map<Long, String> ciclos = porId(cicloAuditoriaRepository.findAllById(ids(procedimientos, ProcedimientoAuditoria::getCicloId)),
				CicloAuditoria::getId, CicloAuditoria::getNombre);
		return procedimientos.stream()
				.map(p -> new ProcedimientoResponse(
						p.getId(),
						p.getFaseId(),
						p.getRiesgoId(),
						riesgos.get(p.getRiesgoId()),
						p.getCicloId(),
						ciclos.get(p.getCicloId()),
						p.getCuenta(),
						p.getProcedimiento(),
						p.getAserciones().stream().sorted().toList(),
						p.getResponsable(),
						p.getReferenciaPapelTrabajo(),
						p.getReferenciaNia(),
						p.isSugeridoPorIa(),
						p.isSinRespaldoNormativo(),
						p.getJustificacionAceptacion(),
						p.getCreadoEn(),
						p.getActualizadoEn()))
				.toList();
	}

	private ProcedimientoAuditoria obtener(Long id) {
		return repository.findById(id).orElseThrow(() -> new ProcedimientoNoEncontradoException(id));
	}

	private static List<Long> ids(Collection<ProcedimientoAuditoria> ps, Function<ProcedimientoAuditoria, Long> campo) {
		return ps.stream().map(campo).filter(Objects::nonNull).distinct().toList();
	}

	private static <T> Map<Long, String> porId(List<T> filas, Function<T, Long> id, Function<T, String> nombre) {
		return filas.stream().collect(Collectors.toMap(id, nombre));
	}

	private static String vacioANull(String valor) {
		return valor == null || valor.isBlank() ? null : valor.strip();
	}
}
