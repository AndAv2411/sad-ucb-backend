package bo.edu.ucb.saducb.modules.programa.service;

import static bo.edu.ucb.saducb.common.Limites.MAX_CUENTA_PROCEDIMIENTO;

import bo.edu.ucb.saducb.common.NombreComparable;
import bo.edu.ucb.saducb.common.exception.BaseConocimientoVaciaException;
import bo.edu.ucb.saducb.common.exception.ConsultaIaEnCursoException;
import bo.edu.ucb.saducb.common.exception.SinRiesgosEvaluadosException;
import bo.edu.ucb.saducb.modules.diccionario.entity.EstadoIndexacionIa;
import bo.edu.ucb.saducb.modules.diccionario.repository.DiccionarioDocumentoRepository;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.modules.programa.dto.SugerenciasProcedimientoResponse;
import bo.edu.ucb.saducb.modules.programa.dto.SugerenciasProcedimientoResponse.RiesgoConsultado;
import bo.edu.ucb.saducb.modules.programa.dto.SugerenciasProcedimientoResponse.Sugerencia;
import bo.edu.ucb.saducb.modules.programa.entity.Asercion;
import bo.edu.ucb.saducb.modules.programa.entity.ProcedimientoAuditoria;
import bo.edu.ucb.saducb.modules.programa.repository.ProcedimientoAuditoriaRepository;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoRepository;
import bo.edu.ucb.saducb.modules.riesgo.entity.NivelRiesgo;
import bo.edu.ucb.saducb.modules.riesgo.entity.Riesgo;
import bo.edu.ucb.saducb.modules.riesgo.repository.RiesgoRepository;
import bo.edu.ucb.saducb.modules.riesgo.service.ContextoDelProyecto;
import bo.edu.ucb.saducb.modules.riesgo.service.EnmascaradoDelProyecto;
import bo.edu.ucb.saducb.modules.riesgo.service.ModeloRiesgoAuditoria;
import bo.edu.ucb.saducb.shared.ia.ConsultasIaEnCurso;
import bo.edu.ucb.saducb.shared.ia.Enmascarador;
import bo.edu.ucb.saducb.shared.ia.IaClient;
import bo.edu.ucb.saducb.shared.ia.RagConsultaLog;
import bo.edu.ucb.saducb.shared.ia.RagConsultaLogRepository;
import bo.edu.ucb.saducb.shared.ia.RespuestaSugerenciasProcedimiento;
import bo.edu.ucb.saducb.shared.ia.SolicitudSugerenciasProcedimiento;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Punto 2 del candado pedagógico: la IA propone procedimientos del programa de auditoría (5.3) para responder a los
 * riesgos evaluados en 4.3, con su referencia a las NIA (sobre todo la 330). Mismo candado que el punto 1: no guarda
 * nada, enmascara lo que sale y registra la consulta.
 *
 * <p><b>Qué riesgos se consultan.</b> Cada procedimiento sugerido cuesta ~10 s de generación con el modelo local, así
 * que no se piden para toda la matriz: van primero los riesgos que todavía no tienen procedimientos y, entre ellos, los
 * de mayor puntuación. Los que quedan fuera se informan, y se cubren pidiendo de nuevo una vez atendidos los primeros.
 *
 * <p>Sin {@code @Transactional}, por lo mismo que {@code SugerenciaRiesgoService}.
 */
@Service
public class SugerenciaProcedimientoService {

	static final int MAXIMO_RIESGOS = 4;
	static final int POR_RIESGO = 2;
	/** Con 6 la consulta llegó a 170 s en el equipo de la demostración (2026-09-29); con 4, alrededor de 1 minuto. */
	static final int MAXIMO_SUGERENCIAS = 4;
	static final int FRAGMENTOS_NORMATIVOS = 6;

	private final ProcedimientoService procedimientoService;
	private final ProcedimientoAuditoriaRepository procedimientoRepository;
	private final FaseRepository faseRepository;
	private final FaseService faseService;
	private final ProyectoRepository proyectoRepository;
	private final RiesgoRepository riesgoRepository;
	private final DiccionarioDocumentoRepository diccionarioDocumentoRepository;
	private final EnmascaradoDelProyecto enmascaradoDelProyecto;
	private final ContextoDelProyecto contextoDelProyecto;
	private final IaClient iaClient;
	private final RagConsultaLogRepository ragConsultaLogRepository;
	private final ConsultasIaEnCurso consultasEnCurso;

	public SugerenciaProcedimientoService(
			ProcedimientoService procedimientoService,
			ProcedimientoAuditoriaRepository procedimientoRepository,
			FaseRepository faseRepository,
			FaseService faseService,
			ProyectoRepository proyectoRepository,
			RiesgoRepository riesgoRepository,
			DiccionarioDocumentoRepository diccionarioDocumentoRepository,
			EnmascaradoDelProyecto enmascaradoDelProyecto,
			ContextoDelProyecto contextoDelProyecto,
			IaClient iaClient,
			ConsultasIaEnCurso consultasEnCurso,
			RagConsultaLogRepository ragConsultaLogRepository) {
		this.procedimientoService = procedimientoService;
		this.procedimientoRepository = procedimientoRepository;
		this.faseRepository = faseRepository;
		this.faseService = faseService;
		this.proyectoRepository = proyectoRepository;
		this.riesgoRepository = riesgoRepository;
		this.diccionarioDocumentoRepository = diccionarioDocumentoRepository;
		this.enmascaradoDelProyecto = enmascaradoDelProyecto;
		this.contextoDelProyecto = contextoDelProyecto;
		this.iaClient = iaClient;
		this.consultasEnCurso = consultasEnCurso;
		this.ragConsultaLogRepository = ragConsultaLogRepository;
	}

	public SugerenciasProcedimientoResponse sugerir(Long faseId, Long usuarioId) {
		Fase fase = procedimientoService.faseDelPrograma(faseId);
		faseService.validarNoAprobada(faseId);
		Long proyectoId = fase.getProyectoId();
		List<Fase> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId);
		Map<String, Long> faseIdPorCodigo = fases.stream().collect(Collectors.toMap(Fase::getCodigo, Fase::getId));
		Long fase43 = faseIdPorCodigo.get("4.3");
		List<Riesgo> riesgos = fase43 == null ? List.of() : riesgoRepository.findByFaseIdOrderByCreadoEnDesc(fase43);
		if (riesgos.isEmpty()) {
			throw new SinRiesgosEvaluadosException();
		}
		if (!diccionarioDocumentoRepository.existsByEstadoIa(EstadoIndexacionIa.INDEXADO)) {
			throw new BaseConocimientoVaciaException();
		}
		// Una consulta a la vez por sub-fase: la segunda quedaría en cola detrás de la primera en el modelo, que atiende
		// de a una, para dar las mismas sugerencias el doble de tarde (ver ConsultasIaEnCurso).
		if (!consultasEnCurso.tomar(faseId)) {
			throw new ConsultaIaEnCursoException();
		}
		try {
			List<ProcedimientoAuditoria> existentes = procedimientoRepository.findByFaseIdOrderByCreadoEnAscIdAsc(faseId);
			List<Riesgo> elegidos = priorizar(riesgos, existentes).stream().limit(MAXIMO_RIESGOS).toList();

			Proyecto proyecto = proyectoRepository.findById(proyectoId).orElseThrow();
			Enmascarador enmascarador = enmascaradoDelProyecto.para(proyecto, faseIdPorCodigo);
			List<SolicitudSugerenciasProcedimiento.Riesgo> paraIa = elegidos.stream()
					.map(r -> new SolicitudSugerenciasProcedimiento.Riesgo(
							r.getId(),
							enmascarador.enmascarar(r.getDescripcion()),
							enmascarador.enmascarar(r.getCicloNombre()),
							nivelDe(r),
							r.getRiesgoDeteccion() == null ? null : r.getRiesgoDeteccion().name(),
							enmascarador.enmascarar(r.getEstrategiaControl()),
							enmascarador.enmascarar(r.getComentarios())))
					.toList();
			ContextoDelProyecto.Contexto adicional = contextoDelProyecto.armar(proyecto, fases, enmascarador, true);
			List<String> procedimientosExistentes = existentes.stream()
					.map(ProcedimientoAuditoria::getProcedimiento)
					.map(enmascarador::enmascarar)
					.toList();

			RespuestaSugerenciasProcedimiento respuesta = iaClient.sugerirProcedimientos(new SolicitudSugerenciasProcedimiento(
					proyectoId, paraIa, procedimientosExistentes, MAXIMO_SUGERENCIAS, POR_RIESGO, FRAGMENTOS_NORMATIVOS,
					adicional.datos()));

			ragConsultaLogRepository.save(new RagConsultaLog(usuarioId, proyectoId, RagConsultaLog.SUGERENCIA_PROCEDIMIENTO,
					respuesta.promptUsado(), respuesta.respuestaModelo()));

			Map<Long, Riesgo> porId = elegidos.stream().collect(Collectors.toMap(Riesgo::getId, Function.identity()));
			List<Sugerencia> sugerencias = respuesta.sugerencias().stream()
					// Defensa: el servicio ya descarta lo que no responde a un riesgo enviado, pero un id ajeno acá
					// dejaría colgar un procedimiento de cualquier riesgo.
					.filter(s -> porId.containsKey(s.riesgoId()))
					.map(s -> new Sugerencia(
							s.riesgoId(),
							porId.get(s.riesgoId()).getDescripcion(),
							porId.get(s.riesgoId()).getCicloId(),
							cuentaDe(porId.get(s.riesgoId()), s.cuenta(), enmascarador),
							enmascarador.restituir(s.procedimiento()),
							asercion(s.asercion()) == null ? List.<Asercion>of() : List.of(asercion(s.asercion())),
							s.referenciaNia(),
							enmascarador.restituir(s.justificacion())))
					.toList();
			return new SugerenciasProcedimientoResponse(
					sugerencias,
					elegidos.stream().map(r -> new RiesgoConsultado(r.getId(), r.getDescripcion())).toList(),
					riesgos.size() - elegidos.size(),
					respuesta.normasConsultadas().stream().distinct().toList(),
					adicional.fuentes(),
					respuesta.modelo());
		} finally {
			consultasEnCurso.soltar(faseId);
		}
	}

	/** Primero los que tienen menos procedimientos; a igualdad, los de mayor puntuación (sin valorar, al final). */
	static List<Riesgo> priorizar(List<Riesgo> riesgos, List<ProcedimientoAuditoria> existentes) {
		Map<Long, Long> cubiertos = existentes.stream()
				.map(ProcedimientoAuditoria::getRiesgoId)
				.filter(Objects::nonNull)
				.collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
		return riesgos.stream()
				.sorted(Comparator.<Riesgo>comparingLong(r -> cubiertos.getOrDefault(r.getId(), 0L))
						.thenComparing(r -> r.getPuntuacion() == null ? 0 : r.getPuntuacion(), Comparator.reverseOrder()))
				.toList();
	}

	/**
	 * La cuenta que propuso la IA, solo si el riesgo no tiene ciclo: con ciclo, el procedimiento va en el del riesgo y
	 * mandar las dos cosas daría 400 al aceptar. Restituida y recortada al largo de la columna.
	 */
	static String cuentaDe(Riesgo riesgo, String cuenta, Enmascarador enmascarador) {
		if (riesgo.getCicloId() != null || cuenta == null || cuenta.isBlank()) {
			return null;
		}
		String limpia = NombreComparable.limpio(enmascarador.restituir(cuenta));
		return limpia.length() > MAX_CUENTA_PROCEDIMIENTO ? limpia.substring(0, MAX_CUENTA_PROCEDIMIENTO).strip() : limpia;
	}

	/** El de incorrección material si ya se valoró el control; si no, el inherente. */
	private static String nivelDe(Riesgo r) {
		NivelRiesgo inherente = ModeloRiesgoAuditoria.inherenteDe(r.getPuntuacion());
		NivelRiesgo material = ModeloRiesgoAuditoria.incorreccionMaterial(inherente, r.getRiesgoControl());
		NivelRiesgo nivel = material != null ? material : inherente;
		return nivel == null ? null : nivel.name();
	}

	private static Asercion asercion(String valor) {
		if (valor == null) {
			return null;
		}
		try {
			return Asercion.valueOf(valor);
		} catch (IllegalArgumentException ex) {
			return null;
		}
	}
}
