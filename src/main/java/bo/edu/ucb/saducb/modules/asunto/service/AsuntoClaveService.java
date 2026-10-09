package bo.edu.ucb.saducb.modules.asunto.service;

import bo.edu.ucb.saducb.common.NombreComparable;
import bo.edu.ucb.saducb.common.exception.AsuntoClaveNoEncontradoException;
import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.common.exception.FaseNoEncontradaException;
import bo.edu.ucb.saducb.modules.actividad.entity.TipoActividad;
import bo.edu.ucb.saducb.modules.actividad.service.ActividadProyectoService;
import bo.edu.ucb.saducb.modules.asunto.dto.AsuntoClaveRequest;
import bo.edu.ucb.saducb.modules.asunto.dto.AsuntoClaveResponse;
import bo.edu.ucb.saducb.modules.asunto.entity.AsuntoClave;
import bo.edu.ucb.saducb.modules.asunto.repository.AsuntoClaveRepository;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.shared.ia.JustificacionAceptacion;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import java.util.Objects;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Los asuntos clave de auditoría de la sub-fase 5.1 (V53, B7 del Dr. Mendoza): un CRUD como el programa de la 5.3,
 * con el mismo bloqueo optimista. Escribir uno es editar el contenido de la sub-fase: la pasa a «En proceso» y no se
 * puede con la sub-fase revisada o aprobada ({@code registrarEdicion}).
 */
@Service
public class AsuntoClaveService {

	public static final String CODIGO_FASE = "5.1";

	private final AsuntoClaveRepository repository;
	private final FaseRepository faseRepository;
	private final FaseService faseService;
	private final ActividadProyectoService actividadService;

	@PersistenceContext
	private EntityManager entityManager;

	public AsuntoClaveService(
			AsuntoClaveRepository repository,
			FaseRepository faseRepository,
			FaseService faseService,
			ActividadProyectoService actividadService) {
		this.repository = repository;
		this.faseRepository = faseRepository;
		this.faseService = faseService;
		this.actividadService = actividadService;
	}

	@Transactional(readOnly = true)
	public List<AsuntoClaveResponse> listar(Long faseId) {
		faseDeAsuntos(faseId);
		return repository.findByFaseIdOrderByCreadoEnAscIdAsc(faseId).stream().map(AsuntoClaveResponse::desde).toList();
	}

	@Transactional
	public AsuntoClaveResponse crear(Long faseId, AsuntoClaveRequest request) {
		faseDeAsuntos(faseId);
		faseService.registrarEdicion(faseId);
		AsuntoClave a = new AsuntoClave();
		a.setFaseId(faseId);
		copiarCampos(a, request);
		// La procedencia de la IA, solo al crear (V56): editar no la cambia.
		a.setSugeridoPorIa(Boolean.TRUE.equals(request.sugeridoPorIa()));
		a.setSinRespaldoNormativo(a.isSugeridoPorIa() && Boolean.TRUE.equals(request.sinRespaldoNormativo()));
		a.setJustificacionAceptacion(
				JustificacionAceptacion.alCrear(a.isSugeridoPorIa(), request.justificacionAceptacion()));
		repository.saveAndFlush(a);
		// Releer por el redondeo de actualizado_en a microsegundos (mismo motivo que en ProcedimientoService).
		entityManager.refresh(a);
		if (a.isSugeridoPorIa()) {
			actividadService.registrarEnFase(faseId, TipoActividad.SUGERENCIA_IA_ACEPTADA, "que", "ASUNTO_CLAVE",
					"titulo", a.getTitulo(), "justificacion", a.getJustificacionAceptacion(),
					"sinRespaldo", a.isSinRespaldoNormativo() ? true : null);
		}
		return AsuntoClaveResponse.desde(a);
	}

	@Transactional
	public AsuntoClaveResponse actualizar(Long id, AsuntoClaveRequest request) {
		AsuntoClave a = obtener(id);
		faseService.registrarEdicion(a.getFaseId());
		if (request.version() != null && !Objects.equals(request.version(), a.getActualizadoEn())) {
			throw new OptimisticLockingFailureException(
					"La versión enviada para el asunto clave " + id + " no coincide con la actual.");
		}
		copiarCampos(a, request);
		a.setJustificacionAceptacion(JustificacionAceptacion.alEditar(
				a.isSugeridoPorIa(), a.getJustificacionAceptacion(), request.justificacionAceptacion()));
		repository.saveAndFlush(a);
		entityManager.refresh(a);
		return AsuntoClaveResponse.desde(a);
	}

	@Transactional
	public void eliminar(Long id) {
		AsuntoClave a = obtener(id);
		faseService.registrarEdicion(a.getFaseId());
		repository.delete(a);
	}

	/** La fase, si es la 5.1. Cualquier otra sub-fase no tiene asuntos clave: 400. */
	public Fase faseDeAsuntos(Long faseId) {
		Fase fase = faseRepository.findById(faseId).orElseThrow(() -> new FaseNoEncontradaException(faseId));
		if (!CODIGO_FASE.equals(fase.getCodigo())) {
			throw new CampoInvalidoException("faseId", "los asuntos clave de auditoría son de la sub-fase 5.1");
		}
		return fase;
	}

	private static void copiarCampos(AsuntoClave a, AsuntoClaveRequest request) {
		a.setTitulo(NombreComparable.limpio(request.titulo()));
		a.setPracticaEmpresa(vacioANull(request.practicaEmpresa()));
		a.setCriterioNormativo(vacioANull(request.criterioNormativo()));
		a.setRespuestaAuditor(vacioANull(request.respuestaAuditor()));
		a.setFuente(vacioANull(request.fuente()));
	}

	private AsuntoClave obtener(Long id) {
		return repository.findById(id).orElseThrow(() -> new AsuntoClaveNoEncontradoException(id));
	}

	private static String vacioANull(String valor) {
		return valor == null || valor.isBlank() ? null : valor.strip();
	}
}
