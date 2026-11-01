package bo.edu.ucb.saducb.modules.asunto.service;

import static bo.edu.ucb.saducb.common.Limites.MAX_TITULO_ASUNTO_CLAVE;

import bo.edu.ucb.saducb.common.NombreComparable;
import bo.edu.ucb.saducb.common.exception.SinDatosParaAsuntosClaveException;
import bo.edu.ucb.saducb.modules.asunto.dto.SugerenciasAsuntoClaveResponse;
import bo.edu.ucb.saducb.modules.asunto.dto.SugerenciasAsuntoClaveResponse.Sugerencia;
import bo.edu.ucb.saducb.modules.asunto.entity.AsuntoClave;
import bo.edu.ucb.saducb.modules.asunto.repository.AsuntoClaveRepository;
import bo.edu.ucb.saducb.modules.diccionario.service.DocumentosPorUsoIa;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoRepository;
import bo.edu.ucb.saducb.modules.riesgo.entity.NivelRiesgo;
import bo.edu.ucb.saducb.modules.riesgo.entity.Riesgo;
import bo.edu.ucb.saducb.modules.riesgo.repository.RiesgoRepository;
import bo.edu.ucb.saducb.modules.riesgo.service.ContextoDelProyecto;
import bo.edu.ucb.saducb.modules.riesgo.service.EnmascaradoDelProyecto;
import bo.edu.ucb.saducb.modules.riesgo.service.ModeloRiesgoAuditoria;
import bo.edu.ucb.saducb.modules.riesgo.service.PerfilDeLaEntidad;
import bo.edu.ucb.saducb.shared.ia.ConsultasIaEnCurso;
import bo.edu.ucb.saducb.shared.ia.Enmascarador;
import bo.edu.ucb.saducb.shared.ia.IaClient;
import bo.edu.ucb.saducb.shared.ia.LimiteConsultasIa;
import bo.edu.ucb.saducb.shared.ia.RagConsultaLog;
import bo.edu.ucb.saducb.shared.ia.RagConsultaLogRepository;
import bo.edu.ucb.saducb.shared.ia.RespuestaSugerenciasAsuntoClave;
import bo.edu.ucb.saducb.shared.ia.SolicitudSugerenciasAsuntoClave;
import bo.edu.ucb.saducb.shared.ia.UsoIa;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Punto 3 del candado pedagógico (B7c del Dr. Mendoza, 2026-10-08): la IA propone asuntos clave para la 5.1, con los
 * tres campos de los docentes. Mismo candado que los otros dos: no guarda nada, enmascara lo que sale, restituye lo que
 * vuelve y registra la consulta.
 *
 * <p>Lee el perfil de 1.1 y 1.2, los riesgos de 4.3 (los de mayor puntuación primero), el contexto del proyecto
 * (materialidad, alcance, hallazgos, observaciones) y los asuntos que la 5.1 ya tiene. A diferencia de la 5.3, no
 * exige riesgos: un asunto clave puede salir del perfil (una adquisición, un juicio grande). Pero sin perfil y sin
 * riesgos responde 409 antes de consultar: el modelo inventaría una entidad.
 *
 * <p>Sin {@code @Transactional}, por lo mismo que {@code SugerenciaRiesgoService}.
 */
@Service
public class SugerenciaAsuntoClaveService {

	/** Con tres, la consulta tardó entre 50 y 75 s en el equipo de desarrollo (2026-10-08). */
	static final int MAXIMO_SUGERENCIAS = 3;
	/** Uno por consulta de búsqueda (el tema, cada riesgo, el contexto): ver app/asuntos.py del servicio. */
	static final int FRAGMENTOS = 8;
	static final int MAXIMO_RIESGOS = 6;

	private final AsuntoClaveService asuntoClaveService;
	private final AsuntoClaveRepository asuntoClaveRepository;
	private final FaseRepository faseRepository;
	private final FaseService faseService;
	private final ProyectoRepository proyectoRepository;
	private final RiesgoRepository riesgoRepository;
	private final EnmascaradoDelProyecto enmascaradoDelProyecto;
	private final PerfilDeLaEntidad perfilDeLaEntidad;
	private final ContextoDelProyecto contextoDelProyecto;
	private final IaClient iaClient;
	private final ConsultasIaEnCurso consultasEnCurso;
	private final LimiteConsultasIa limiteConsultas;
	private final RagConsultaLogRepository ragConsultaLogRepository;
	private final DocumentosPorUsoIa documentosPorUsoIa;

	public SugerenciaAsuntoClaveService(
			AsuntoClaveService asuntoClaveService,
			AsuntoClaveRepository asuntoClaveRepository,
			FaseRepository faseRepository,
			FaseService faseService,
			ProyectoRepository proyectoRepository,
			RiesgoRepository riesgoRepository,
			EnmascaradoDelProyecto enmascaradoDelProyecto,
			PerfilDeLaEntidad perfilDeLaEntidad,
			ContextoDelProyecto contextoDelProyecto,
			IaClient iaClient,
			ConsultasIaEnCurso consultasEnCurso,
			LimiteConsultasIa limiteConsultas,
			RagConsultaLogRepository ragConsultaLogRepository,
			DocumentosPorUsoIa documentosPorUsoIa) {
		this.asuntoClaveService = asuntoClaveService;
		this.asuntoClaveRepository = asuntoClaveRepository;
		this.faseRepository = faseRepository;
		this.faseService = faseService;
		this.proyectoRepository = proyectoRepository;
		this.riesgoRepository = riesgoRepository;
		this.enmascaradoDelProyecto = enmascaradoDelProyecto;
		this.perfilDeLaEntidad = perfilDeLaEntidad;
		this.contextoDelProyecto = contextoDelProyecto;
		this.iaClient = iaClient;
		this.consultasEnCurso = consultasEnCurso;
		this.limiteConsultas = limiteConsultas;
		this.ragConsultaLogRepository = ragConsultaLogRepository;
		this.documentosPorUsoIa = documentosPorUsoIa;
	}

	public SugerenciasAsuntoClaveResponse sugerir(Long faseId, Long usuarioId) {
		Fase fase = asuntoClaveService.faseDeAsuntos(faseId);
		// Revisada o aprobada no se le pueden agregar asuntos: consultar a la IA sería gastar un minuto en nada.
		faseService.validarNoAprobada(faseId);
		Long proyectoId = fase.getProyectoId();
		List<Fase> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId);
		Map<String, Long> faseIdPorCodigo = fases.stream().collect(Collectors.toMap(Fase::getCodigo, Fase::getId));
		Proyecto proyecto = proyectoRepository.findById(proyectoId).orElseThrow();
		Enmascarador enmascarador = enmascaradoDelProyecto.para(proyecto, faseIdPorCodigo);
		Map<String, String> perfil = perfilDeLaEntidad.armar(faseIdPorCodigo, enmascarador);
		Long fase43 = faseIdPorCodigo.get("4.3");
		List<Riesgo> riesgos = fase43 == null ? List.of() : riesgoRepository.findByFaseIdOrderByCreadoEnDesc(fase43);
		if (perfil.isEmpty() && riesgos.isEmpty()) {
			throw new SinDatosParaAsuntosClaveException();
		}

		consultasEnCurso.tomar(faseId);
		try {
			limiteConsultas.validar(proyectoId);
			List<Riesgo> elegidos = riesgos.stream()
					.sorted(Comparator.comparing((Riesgo r) -> r.getPuntuacion() == null ? 0 : r.getPuntuacion())
							.reversed())
					.limit(MAXIMO_RIESGOS)
					.toList();
			List<SolicitudSugerenciasAsuntoClave.Riesgo> paraIa = elegidos.stream()
					.map(r -> new SolicitudSugerenciasAsuntoClave.Riesgo(
							enmascarador.enmascarar(r.getDescripcion()),
							enmascarador.enmascarar(r.getCicloNombre()),
							nivelDe(r)))
					.toList();
			ContextoDelProyecto.Contexto adicional = contextoDelProyecto.armar(proyecto, fases, enmascarador, false);
			List<String> existentes = asuntoClaveRepository.findByFaseIdOrderByCreadoEnAscIdAsc(faseId).stream()
					.map(AsuntoClave::getTitulo)
					.map(enmascarador::enmascarar)
					.toList();

			RespuestaSugerenciasAsuntoClave respuesta = iaClient.sugerirAsuntosClave(new SolicitudSugerenciasAsuntoClave(
					proyectoId, perfil, paraIa, existentes, MAXIMO_SUGERENCIAS, FRAGMENTOS, adicional.datos(),
					documentosPorUsoIa.excluidosPara(UsoIa.ASUNTOS_CLAVE)));

			// Enmascarado, tal como salió y volvió: el registro académico no guarda los nombres reales.
			ragConsultaLogRepository.save(new RagConsultaLog(usuarioId, proyectoId, RagConsultaLog.SUGERENCIA_ASUNTO_CLAVE,
					respuesta.promptUsado(), respuesta.respuestaModelo()));

			List<Sugerencia> sugerencias = respuesta.sugerencias().stream()
					.filter(s -> s.titulo() != null && !s.titulo().isBlank())
					.map(s -> new Sugerencia(
							titulo(enmascarador.restituir(s.titulo())),
							enmascarador.restituir(s.practicaEmpresa()),
							enmascarador.restituir(s.criterioNormativo()),
							enmascarador.restituir(s.respuestaAuditor()),
							s.fuente(),
							enmascarador.restituir(s.justificacion())))
					.toList();

			List<String> fuentes = new ArrayList<>();
			if (!perfil.isEmpty()) {
				fuentes.add("Perfil de la entidad de 1.1 y 1.2");
			}
			if (!elegidos.isEmpty()) {
				fuentes.add(elegidos.size() == 1 ? "1 riesgo de 4.3" : elegidos.size() + " riesgos de 4.3, los de mayor nivel");
			}
			fuentes.addAll(adicional.fuentes());
			if (!existentes.isEmpty()) {
				fuentes.add(existentes.size() == 1
						? "1 asunto clave ya registrado, para no repetirlo"
						: existentes.size() + " asuntos clave ya registrados, para no repetirlos");
			}
			return new SugerenciasAsuntoClaveResponse(
					sugerencias,
					fuentes,
					respuesta.normasConsultadas().stream().distinct().toList(),
					respuesta.respaldo(),
					respuesta.modelo());
		} finally {
			consultasEnCurso.soltar(faseId);
		}
	}

	/** Limpio y dentro del largo de la columna: restituir un nombre real puede alargarlo. */
	static String titulo(String valor) {
		String limpio = NombreComparable.limpio(valor);
		return limpio.length() > MAX_TITULO_ASUNTO_CLAVE ? limpio.substring(0, MAX_TITULO_ASUNTO_CLAVE).strip() : limpio;
	}

	private static String nivelDe(Riesgo r) {
		NivelRiesgo nivel = ModeloRiesgoAuditoria.nivelVigente(r.getPuntuacion(), r.getRiesgoControl());
		return nivel == null ? null : nivel.name();
	}
}
