package bo.edu.ucb.saducb.modules.riesgo.service;

import bo.edu.ucb.saducb.common.exception.ArchivoNoEncontradoException;
import bo.edu.ucb.saducb.common.exception.BaseConocimientoVaciaException;
import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.common.exception.ConsultaIaEnCursoException;
import bo.edu.ucb.saducb.common.exception.DocumentoNoProcesableException;
import bo.edu.ucb.saducb.common.exception.FaseNoEncontradaException;
import bo.edu.ucb.saducb.modules.ciclo.entity.CicloAuditoria;
import bo.edu.ucb.saducb.modules.ciclo.repository.CicloAuditoriaRepository;
import bo.edu.ucb.saducb.modules.cuestionario.entity.EstadoPregunta;
import bo.edu.ucb.saducb.modules.cuestionario.repository.PreguntaCuestionarioRepository;
import bo.edu.ucb.saducb.modules.conocimiento.entity.EntornoExterno;
import bo.edu.ucb.saducb.modules.conocimiento.entity.NaturalezaEntidad;
import bo.edu.ucb.saducb.modules.conocimiento.repository.EntornoExternoRepository;
import bo.edu.ucb.saducb.modules.conocimiento.repository.NaturalezaEntidadRepository;
import bo.edu.ucb.saducb.modules.diccionario.entity.EstadoIndexacionIa;
import bo.edu.ucb.saducb.modules.diccionario.repository.DiccionarioDocumentoRepository;
import bo.edu.ucb.saducb.modules.evidencia.entity.ContextoEvidencia;
import bo.edu.ucb.saducb.modules.evidencia.entity.Evidencia;
import bo.edu.ucb.saducb.modules.evidencia.repository.EvidenciaRepository;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoRepository;
import bo.edu.ucb.saducb.modules.riesgo.dto.SugerenciasRiesgoResponse;
import bo.edu.ucb.saducb.modules.riesgo.dto.SugerenciasRiesgoResponse.CuestionarioOmitido;
import bo.edu.ucb.saducb.modules.riesgo.dto.SugerenciasRiesgoResponse.Sugerencia;
import bo.edu.ucb.saducb.modules.riesgo.entity.Riesgo;
import bo.edu.ucb.saducb.modules.riesgo.repository.RiesgoRepository;
import bo.edu.ucb.saducb.shared.ia.ConsultasIaEnCurso;
import bo.edu.ucb.saducb.shared.ia.Enmascarador;
import bo.edu.ucb.saducb.shared.ia.IaClient;
import bo.edu.ucb.saducb.shared.ia.RagConsultaLog;
import bo.edu.ucb.saducb.shared.ia.RagConsultaLogRepository;
import bo.edu.ucb.saducb.shared.ia.RespuestaSugerenciasRiesgo;
import bo.edu.ucb.saducb.shared.ia.SolicitudSugerenciasRiesgo;
import bo.edu.ucb.saducb.shared.storage.StorageService;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Punto 1 del candado pedagógico: sugerencias de riesgos con IA para la matriz de 4.3 (caso de uso "Obtener
 * sugerencias de riesgos con IA", HANDOFF.md §7).
 *
 * <p>Reúne el contexto del proyecto —el perfil de 1.1 y 1.2 y el texto de los cuestionarios de 3.1—, lo enmascara,
 * consulta al servicio de IA, registra la consulta en {@code rag_consulta_log} y devuelve las sugerencias con los
 * nombres reales restituidos. <b>No guarda ningún riesgo</b>: la IA sugiere y el estudiante decide.
 *
 * <p>Sin {@code @Transactional} a propósito: la consulta al modelo local tarda alrededor de un minuto, y tener una
 * transacción (y una conexión del pool) abierta todo ese tiempo solo por unas lecturas sería desperdiciarla. Cada
 * lectura y la escritura del registro usan su propia transacción corta.
 */
@Service
public class SugerenciaRiesgoService {

	static final String CODIGO_FASE = "4.3";
	/** Cuántas sugerencias se piden. Cada una cuesta unos 10 s de generación en el modelo local (RNF-02). */
	static final int MAXIMO_SUGERENCIAS = 5;
	static final int FRAGMENTOS_NORMATIVOS = 5;
	/** Los más recientes. El servicio de IA recorta el texto de todos modos; esto acota las lecturas. */
	static final int MAXIMO_CUESTIONARIOS = 10;

	private final FaseRepository faseRepository;
	private final FaseService faseService;
	private final ProyectoRepository proyectoRepository;
	private final EntornoExternoRepository entornoExternoRepository;
	private final NaturalezaEntidadRepository naturalezaEntidadRepository;
	private final RiesgoRepository riesgoRepository;
	private final EvidenciaRepository evidenciaRepository;
	private final CicloAuditoriaRepository cicloAuditoriaRepository;
	private final DiccionarioDocumentoRepository diccionarioDocumentoRepository;
	private final StorageService storageService;
	private final IaClient iaClient;
	private final EnmascaradoDelProyecto enmascaradoDelProyecto;
	private final ContextoDelProyecto contextoDelProyecto;
	private final RagConsultaLogRepository ragConsultaLogRepository;
	private final ConsultasIaEnCurso consultasEnCurso;
	private final PreguntaCuestionarioRepository preguntaCuestionarioRepository;

	public SugerenciaRiesgoService(
			FaseRepository faseRepository,
			FaseService faseService,
			ProyectoRepository proyectoRepository,
			EntornoExternoRepository entornoExternoRepository,
			NaturalezaEntidadRepository naturalezaEntidadRepository,
			RiesgoRepository riesgoRepository,
			EvidenciaRepository evidenciaRepository,
			CicloAuditoriaRepository cicloAuditoriaRepository,
			DiccionarioDocumentoRepository diccionarioDocumentoRepository,
			StorageService storageService,
			IaClient iaClient,
			ConsultasIaEnCurso consultasEnCurso,
			EnmascaradoDelProyecto enmascaradoDelProyecto,
			ContextoDelProyecto contextoDelProyecto,
			RagConsultaLogRepository ragConsultaLogRepository,
			PreguntaCuestionarioRepository preguntaCuestionarioRepository) {
		this.faseRepository = faseRepository;
		this.faseService = faseService;
		this.proyectoRepository = proyectoRepository;
		this.entornoExternoRepository = entornoExternoRepository;
		this.naturalezaEntidadRepository = naturalezaEntidadRepository;
		this.riesgoRepository = riesgoRepository;
		this.evidenciaRepository = evidenciaRepository;
		this.cicloAuditoriaRepository = cicloAuditoriaRepository;
		this.diccionarioDocumentoRepository = diccionarioDocumentoRepository;
		this.storageService = storageService;
		this.iaClient = iaClient;
		this.consultasEnCurso = consultasEnCurso;
		this.enmascaradoDelProyecto = enmascaradoDelProyecto;
		this.contextoDelProyecto = contextoDelProyecto;
		this.ragConsultaLogRepository = ragConsultaLogRepository;
		this.preguntaCuestionarioRepository = preguntaCuestionarioRepository;
	}

	public SugerenciasRiesgoResponse sugerir(Long faseId, Long usuarioId) {
		Fase fase = faseRepository.findById(faseId).orElseThrow(() -> new FaseNoEncontradaException(faseId));
		if (!CODIGO_FASE.equals(fase.getCodigo())) {
			throw new CampoInvalidoException("faseId", "las sugerencias de riesgos con IA son de la sub-fase 4.3");
		}
		// Aprobada, no se le pueden agregar riesgos: consultar a la IA sería gastar un minuto en nada.
		faseService.validarNoAprobada(faseId);
		// Se comprueba antes de leer ningún archivo: sin normas no hay consulta posible, y el servicio de IA
		// respondería lo mismo, pero después de extraer el texto de todos los cuestionarios.
		if (!diccionarioDocumentoRepository.existsByEstadoIa(EstadoIndexacionIa.INDEXADO)) {
			throw new BaseConocimientoVaciaException();
		}
		// Una consulta a la vez por sub-fase: la segunda quedaría en cola detrás de la primera en el modelo, que atiende
		// de a una, para dar las mismas sugerencias el doble de tarde (ver ConsultasIaEnCurso).
		if (!consultasEnCurso.tomar(faseId)) {
			throw new ConsultaIaEnCursoException();
		}
		try {
			Long proyectoId = fase.getProyectoId();
			Proyecto proyecto = proyectoRepository.findById(proyectoId).orElseThrow();
			List<Fase> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId);
			Map<String, Long> faseIdPorCodigo = fases.stream().collect(Collectors.toMap(Fase::getCodigo, Fase::getId));
			EntornoExterno entorno = buscarPorCodigo(faseIdPorCodigo, "1.1", entornoExternoRepository::findByFaseId);
			NaturalezaEntidad naturaleza = buscarPorCodigo(faseIdPorCodigo, "1.2", naturalezaEntidadRepository::findByFaseId);

			Enmascarador enmascarador = enmascaradoDelProyecto.para(proyecto, faseIdPorCodigo);

			Map<String, String> perfil = new LinkedHashMap<>();
			if (entorno != null) {
				agregar(perfil, "sector_economico", entorno.getSectorEconomico(), enmascarador);
				agregar(perfil, "marco_regulatorio", entorno.getMarcoRegulatorio(), enmascarador);
				agregar(perfil, "marco_normativo", entorno.getMarcoNormativo(), enmascarador);
				agregar(perfil, "factores_economicos", entorno.getFactoresEconomicosActuales(), enmascarador);
				agregar(perfil, "objetivos_estrategias", entorno.getObjetivosEstrategias(), enmascarador);
			}
			if (naturaleza != null) {
				agregar(perfil, "actividad_principal", naturaleza.getActividadPrincipal(), enmascarador);
				agregar(perfil, "estructura_propiedad", naturaleza.getEstructuraPropiedad(), enmascarador);
				agregar(perfil, "principales_clientes", naturaleza.getPrincipalesClientes(), enmascarador);
			}

			List<String> leidos = new ArrayList<>();
			List<CuestionarioOmitido> omitidos = new ArrayList<>();
			// Primero las preguntas aprobadas de la 3.1 (V48), que ya pasaron por un revisor; después los archivos.
			List<SolicitudSugerenciasRiesgo.Cuestionario> cuestionarios =
					new ArrayList<>(preguntasAprobadas(faseIdPorCodigo.get("3.1"), enmascarador, leidos));
			cuestionarios.addAll(leerCuestionarios(proyectoId, enmascarador, leidos, omitidos));

			ContextoDelProyecto.Contexto adicional = contextoDelProyecto.armar(proyecto, fases, enmascarador, false);

			List<String> existentes = riesgoRepository.findByFaseIdOrderByCreadoEnDesc(faseId).stream()
					.map(Riesgo::getDescripcion)
					.map(enmascarador::enmascarar)
					.toList();

			// Los nombres de los ciclos van sin enmascarar: son "Ventas", "Nómina"…, no datos de la entidad.
			List<CicloAuditoria> ciclos = cicloAuditoriaRepository.findByProyectoIdOrderByNombreAsc(proyectoId);

			RespuestaSugerenciasRiesgo respuesta = iaClient.sugerirRiesgos(new SolicitudSugerenciasRiesgo(
					proyectoId, perfil, cuestionarios, existentes, MAXIMO_SUGERENCIAS, FRAGMENTOS_NORMATIVOS,
					adicional.datos(), ciclos.stream().map(CicloAuditoria::getNombre).toList()));

			// Enmascarado, tal como salió y volvió: el registro académico no guarda los nombres reales.
			ragConsultaLogRepository.save(new RagConsultaLog(
					usuarioId, proyectoId, RagConsultaLog.SUGERENCIA_RIESGO, respuesta.promptUsado(), respuesta.respuestaModelo()));

			List<Sugerencia> sugerencias = respuesta.sugerencias().stream()
					.map(s -> {
						CicloAuditoria ciclo = cicloPorNombre(ciclos, s.categoria());
						return new Sugerencia(
							enmascarador.restituir(s.descripcion()),
							ciclo == null ? null : ciclo.getId(),
							ciclo == null ? null : ciclo.getNombre(),
							s.impacto(),
							s.probabilidad(),
							s.referenciaNia(),
							enmascarador.restituir(s.justificacion()),
							enmascarador.restituir(s.justificacionNivel()));
					})
					.toList();
			return new SugerenciasRiesgoResponse(
					sugerencias,
					leidos,
					omitidos,
					respuesta.normasConsultadas().stream().distinct().toList(),
					respuesta.contextoRecortado(),
					adicional.fuentes(),
					respuesta.modelo());
		} finally {
			consultasEnCurso.soltar(faseId);
		}
	}

	/**
	 * Las preguntas <b>aprobadas</b> del cuestionario de la 3.1 (V48, B4), una entrada por ciclo, numeradas y
	 * enmascaradas. Las pendientes y las rechazadas no van: todavía no pasaron por un revisor. Viajan como un cuestionario
	 * más, así que el contrato con el servicio de IA no cambia.
	 */
	private List<SolicitudSugerenciasRiesgo.Cuestionario> preguntasAprobadas(
			Long fase31, Enmascarador enmascarador, List<String> leidos) {
		if (fase31 == null) {
			return List.of();
		}
		Map<String, List<String>> porCiclo = new LinkedHashMap<>();
		preguntaCuestionarioRepository.findByFaseIdAndEstadoOrderByCreadoEnAscIdAsc(fase31, EstadoPregunta.APROBADA)
				.forEach(p -> porCiclo.computeIfAbsent(p.getCicloNombre(), c -> new ArrayList<>()).add(p.getTexto()));
		List<SolicitudSugerenciasRiesgo.Cuestionario> resultado = new ArrayList<>();
		porCiclo.forEach((ciclo, textos) -> {
			StringBuilder texto = new StringBuilder();
			for (int i = 0; i < textos.size(); i++) {
				texto.append(i + 1).append(". ").append(textos.get(i)).append('\n');
			}
			String nombre = "Preguntas aprobadas de " + ciclo;
			resultado.add(new SolicitudSugerenciasRiesgo.Cuestionario(
					enmascarador.enmascarar(nombre), enmascarador.enmascarar(texto.toString().strip())));
			leidos.add(nombre + " (" + textos.size() + ")");
		});
		return resultado;
	}

	/**
	 * El texto de los cuestionarios de 3.1, enmascarado. Un archivo que la IA no puede leer no corta la consulta:
	 * queda en {@code omitidos} con su motivo, y la pantalla le dice al estudiante qué se consideró y qué no.
	 */
	private List<SolicitudSugerenciasRiesgo.Cuestionario> leerCuestionarios(
			Long proyectoId, Enmascarador enmascarador, List<String> leidos, List<CuestionarioOmitido> omitidos) {
		List<Evidencia> archivos = evidenciaRepository.buscar(proyectoId, ContextoEvidencia.CUESTIONARIO_CI, null, null);
		Map<Long, String> nombrePorCiclo = cicloAuditoriaRepository.findByProyectoIdOrderByNombreAsc(proyectoId).stream()
				.collect(Collectors.toMap(CicloAuditoria::getId, CicloAuditoria::getNombre));
		Map<String, Integer> usosDelNombre = new HashMap<>();
		List<SolicitudSugerenciasRiesgo.Cuestionario> resultado = new ArrayList<>();

		for (int i = 0; i < archivos.size(); i++) {
			Evidencia archivo = archivos.get(i);
			if (i >= MAXIMO_CUESTIONARIOS) {
				omitidos.add(new CuestionarioOmitido(archivo.getNombreArchivo(),
						"Se leyeron solo los " + MAXIMO_CUESTIONARIOS + " cuestionarios más recientes."));
				continue;
			}
			if (archivo.getTipoMime() != null && archivo.getTipoMime().startsWith("image/")) {
				omitidos.add(new CuestionarioOmitido(archivo.getNombreArchivo(),
						"Es una imagen: la IA lee el texto de archivos PDF, Word (.docx) o Excel (.xlsx)."));
				continue;
			}
			String texto;
			try {
				byte[] contenido = storageService.leer(archivo.getUrlStorage());
				texto = iaClient.extraerTexto(archivo.getNombreArchivo(), contenido, archivo.getTipoMime());
			} catch (DocumentoNoProcesableException ex) {
				omitidos.add(new CuestionarioOmitido(archivo.getNombreArchivo(),
						ex.getMotivo() != null ? ex.getMotivo() : "La IA no pudo leer el archivo."));
				continue;
			} catch (ArchivoNoEncontradoException ex) {
				omitidos.add(new CuestionarioOmitido(archivo.getNombreArchivo(), "El archivo no está en el almacenamiento."));
				continue;
			}
			// Se identifica por su ciclo y no por el nombre del archivo, que puede traer el de la entidad o el de
			// una persona que el enmascarado no conoce.
			String base = nombrePorCiclo.getOrDefault(archivo.getCicloId(), "Cuestionario");
			int uso = usosDelNombre.merge(base, 1, Integer::sum);
			String nombre = uso == 1 ? base : base + " (" + uso + ")";
			resultado.add(new SolicitudSugerenciasRiesgo.Cuestionario(
					enmascarador.enmascarar(nombre), enmascarador.enmascarar(texto)));
			leidos.add(archivo.getNombreArchivo());
		}
		return resultado;
	}

	private static void agregar(Map<String, String> perfil, String clave, String valor, Enmascarador enmascarador) {
		if (valor != null && !valor.isBlank()) {
			perfil.put(clave, enmascarador.enmascarar(valor));
		}
	}

	private <T> T buscarPorCodigo(Map<String, Long> faseIdPorCodigo, String codigo, Function<Long, java.util.Optional<T>> buscador) {
		Long id = faseIdPorCodigo.get(codigo);
		return id == null ? null : buscador.apply(id).orElse(null);
	}

	/** El ciclo del proyecto que nombró la IA, sin mirar mayúsculas; null si no nombró ninguno de la lista. */
	private static CicloAuditoria cicloPorNombre(List<CicloAuditoria> ciclos, String nombre) {
		if (nombre == null || nombre.isBlank()) {
			return null;
		}
		return ciclos.stream()
				.filter(c -> c.getNombre().strip().equalsIgnoreCase(nombre.strip()))
				.findFirst()
				.orElse(null);
	}
}
