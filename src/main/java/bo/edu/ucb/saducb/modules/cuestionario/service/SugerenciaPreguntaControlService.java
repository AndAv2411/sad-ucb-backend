package bo.edu.ucb.saducb.modules.cuestionario.service;

import bo.edu.ucb.saducb.common.exception.SinDatosParaPreguntasControlException;
import bo.edu.ucb.saducb.modules.ciclo.entity.CicloAuditoria;
import bo.edu.ucb.saducb.modules.ciclo.repository.CicloAuditoriaRepository;
import bo.edu.ucb.saducb.modules.cuestionario.dto.SugerenciasPreguntaControlResponse;
import bo.edu.ucb.saducb.modules.cuestionario.dto.SugerenciasPreguntaControlResponse.Sugerencia;
import bo.edu.ucb.saducb.modules.cuestionario.entity.PreguntaCuestionario;
import bo.edu.ucb.saducb.modules.cuestionario.repository.PreguntaCuestionarioRepository;
import bo.edu.ucb.saducb.modules.diccionario.service.DocumentosPorUsoIa;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoRepository;
import bo.edu.ucb.saducb.modules.riesgo.service.ContextoDelProyecto;
import bo.edu.ucb.saducb.modules.riesgo.service.EnmascaradoDelProyecto;
import bo.edu.ucb.saducb.modules.riesgo.service.PerfilDeLaEntidad;
import bo.edu.ucb.saducb.shared.ia.ConsultasIaEnCurso;
import bo.edu.ucb.saducb.shared.ia.Enmascarador;
import bo.edu.ucb.saducb.shared.ia.IaClient;
import bo.edu.ucb.saducb.shared.ia.LimiteConsultasIa;
import bo.edu.ucb.saducb.shared.ia.RagConsultaLog;
import bo.edu.ucb.saducb.shared.ia.RagConsultaLogRepository;
import bo.edu.ucb.saducb.shared.ia.RespuestaSugerenciasPreguntaControl;
import bo.edu.ucb.saducb.shared.ia.SolicitudSugerenciasPreguntaControl;
import bo.edu.ucb.saducb.shared.ia.UsoIa;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;

/**
 * Preguntas para el cuestionario de control interno de la 3.1 sugeridas por la IA (pedido del Dr. Mendoza, 2026-11-29;
 * V74). Mismo candado que los otros puntos: no guarda nada, enmascara lo que sale, restituye lo que vuelve, registra la
 * consulta y descuenta del límite del proyecto. Lo que el estudiante agrega entra por el alta normal de preguntas, con su
 * justificación, y queda pendiente de revisión.
 *
 * <p>Lee el perfil de 1.1 y 1.2, el entendimiento del ciclo (3.2, V70), el contexto del proyecto y las preguntas que el
 * ciclo ya tiene, en cualquier estado. Sin ciclo, las preguntas son del control interno de la entidad en su conjunto.
 * Sin perfil y sin entendimiento responde 409 antes de consultar: las preguntas serían de manual.
 *
 * <p>Sin {@code @Transactional}, por lo mismo que {@code SugerenciaRiesgoService}: la consulta tarda y no debe retener
 * una conexión.
 */
@Service
public class SugerenciaPreguntaControlService {

	static final int MAXIMO_SUGERENCIAS = 5;
	static final int FRAGMENTOS = 6;
	/**
	 * Las que el servicio de IA admite (`preguntas_existentes`, max_length=500): con más, respondería 422 y se vería como
	 * «IA no disponible». Las primeras bastan para no repetir; el prompt solo lista 60.
	 */
	static final int MAXIMO_EXISTENTES = 500;

	private final PreguntaCuestionarioService preguntaService;
	private final PreguntaCuestionarioRepository preguntaRepository;
	private final CicloAuditoriaRepository cicloAuditoriaRepository;
	private final FaseRepository faseRepository;
	private final FaseService faseService;
	private final ProyectoRepository proyectoRepository;
	private final EnmascaradoDelProyecto enmascaradoDelProyecto;
	private final PerfilDeLaEntidad perfilDeLaEntidad;
	private final ContextoDelProyecto contextoDelProyecto;
	private final IaClient iaClient;
	private final ConsultasIaEnCurso consultasEnCurso;
	private final LimiteConsultasIa limiteConsultas;
	private final RagConsultaLogRepository ragConsultaLogRepository;
	private final DocumentosPorUsoIa documentosPorUsoIa;

	public SugerenciaPreguntaControlService(
			PreguntaCuestionarioService preguntaService,
			PreguntaCuestionarioRepository preguntaRepository,
			CicloAuditoriaRepository cicloAuditoriaRepository,
			FaseRepository faseRepository,
			FaseService faseService,
			ProyectoRepository proyectoRepository,
			EnmascaradoDelProyecto enmascaradoDelProyecto,
			PerfilDeLaEntidad perfilDeLaEntidad,
			ContextoDelProyecto contextoDelProyecto,
			IaClient iaClient,
			ConsultasIaEnCurso consultasEnCurso,
			LimiteConsultasIa limiteConsultas,
			RagConsultaLogRepository ragConsultaLogRepository,
			DocumentosPorUsoIa documentosPorUsoIa) {
		this.preguntaService = preguntaService;
		this.preguntaRepository = preguntaRepository;
		this.cicloAuditoriaRepository = cicloAuditoriaRepository;
		this.faseRepository = faseRepository;
		this.faseService = faseService;
		this.proyectoRepository = proyectoRepository;
		this.enmascaradoDelProyecto = enmascaradoDelProyecto;
		this.perfilDeLaEntidad = perfilDeLaEntidad;
		this.contextoDelProyecto = contextoDelProyecto;
		this.iaClient = iaClient;
		this.consultasEnCurso = consultasEnCurso;
		this.limiteConsultas = limiteConsultas;
		this.ragConsultaLogRepository = ragConsultaLogRepository;
		this.documentosPorUsoIa = documentosPorUsoIa;
	}

	public SugerenciasPreguntaControlResponse sugerir(Long faseId, Long cicloId, Long usuarioId) {
		// La 3.1 y un ciclo del proyecto (400 si no); revisada o aprobada no admite preguntas nuevas (409): consultar a la
		// IA sería gastar una consulta en nada.
		Fase fase = preguntaService.faseDelCuestionario(faseId, cicloId);
		faseService.validarNoAprobada(faseId);
		Long proyectoId = fase.getProyectoId();
		List<Fase> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId);
		Map<String, Long> faseIdPorCodigo = fases.stream().collect(Collectors.toMap(Fase::getCodigo, Fase::getId));
		Proyecto proyecto = proyectoRepository.findById(proyectoId).orElseThrow();
		Enmascarador enmascarador = enmascaradoDelProyecto.para(proyecto, faseIdPorCodigo);
		Map<String, String> perfil = perfilDeLaEntidad.armar(faseIdPorCodigo, enmascarador);
		CicloAuditoria ciclo = cicloId == null ? null : cicloAuditoriaRepository.findById(cicloId).orElseThrow();
		String entendimiento = entendimiento(ciclo);
		if (perfil.isEmpty() && entendimiento == null) {
			throw new SinDatosParaPreguntasControlException();
		}

		consultasEnCurso.tomar(faseId);
		try {
			limiteConsultas.validar(proyectoId);
			List<String> existentes = preguntaRepository.findByFaseIdOrderByCreadoEnAscIdAsc(faseId).stream()
					.filter(p -> Objects.equals(p.getCicloId(), cicloId))
					.map(PreguntaCuestionario::getTexto)
					.limit(MAXIMO_EXISTENTES)
					.map(enmascarador::enmascarar)
					.toList();
			ContextoDelProyecto.Contexto adicional = sinEntendimientoDeLosCiclos(
					contextoDelProyecto.armar(proyecto, fases, enmascarador, false));

			RespuestaSugerenciasPreguntaControl respuesta = iaClient.sugerirPreguntasControl(
					new SolicitudSugerenciasPreguntaControl(
							proyectoId,
							perfil,
							ciclo == null ? null : enmascarador.enmascarar(ciclo.getNombre()),
							entendimiento == null ? null : enmascarador.enmascarar(entendimiento),
							existentes,
							MAXIMO_SUGERENCIAS,
							FRAGMENTOS,
							adicional.datos(),
							documentosPorUsoIa.excluidosPara(UsoIa.PREGUNTAS_CONTROL)));

			// Enmascarado, tal como salió y volvió: el registro académico no guarda los nombres reales.
			ragConsultaLogRepository.save(new RagConsultaLog(usuarioId, proyectoId,
					RagConsultaLog.SUGERENCIA_PREGUNTA_CONTROL, respuesta.promptUsado(), respuesta.respuestaModelo()));

			List<Sugerencia> sugerencias = respuesta.sugerencias().stream()
					.filter(s -> s.pregunta() != null && !s.pregunta().isBlank())
					.map(s -> new Sugerencia(
							enmascarador.restituir(s.pregunta()), s.fuente(), enmascarador.restituir(s.justificacion())))
					.toList();

			List<String> fuentes = new ArrayList<>();
			if (!perfil.isEmpty()) {
				fuentes.add("Perfil de la entidad de 1.1 y 1.2");
			}
			if (entendimiento != null) {
				fuentes.add("Entendimiento del ciclo en 3.2");
			}
			fuentes.addAll(adicional.fuentes());
			if (!existentes.isEmpty()) {
				fuentes.add(existentes.size() == 1
						? "1 pregunta que el cuestionario ya tiene, para no repetirla"
						: existentes.size() + " preguntas que el cuestionario ya tiene, para no repetirlas");
			}
			return new SugerenciasPreguntaControlResponse(
					sugerencias,
					fuentes,
					respuesta.normasConsultadas().stream().distinct().toList(),
					respuesta.respaldo(),
					respuesta.modelo());
		} finally {
			consultasEnCurso.soltar(faseId);
		}
	}

	/**
	 * El contexto sin el entendimiento de todos los ciclos: el del ciclo de las preguntas ya va aparte, y el de los demás
	 * no cambia qué controles preguntar en este (y en la lista de lo consultado aparecía dos veces).
	 */
	static ContextoDelProyecto.Contexto sinEntendimientoDeLosCiclos(ContextoDelProyecto.Contexto contexto) {
		Map<String, Object> datos = new LinkedHashMap<>(contexto.datos());
		datos.remove("entendimiento_ciclos");
		List<String> fuentes = contexto.fuentes().stream().filter(f -> !f.startsWith("Entendimiento de ")).toList();
		return new ContextoDelProyecto.Contexto(datos, fuentes);
	}

	/** La narrativa del proceso y la prueba de recorrido del ciclo (3.2, V70), o null si no hay nada escrito. */
	static String entendimiento(CicloAuditoria ciclo) {
		if (ciclo == null) {
			return null;
		}
		List<String> partes = Stream.of(
						rotulo("Narrativa del proceso", ciclo.getNarrativaProceso()),
						rotulo("Prueba de recorrido", ciclo.getPruebaRecorrido()))
				.filter(Objects::nonNull)
				.toList();
		return partes.isEmpty() ? null : String.join("\n", partes);
	}

	private static String rotulo(String nombre, String texto) {
		return texto == null || texto.isBlank() ? null : nombre + ": " + texto.strip();
	}
}
