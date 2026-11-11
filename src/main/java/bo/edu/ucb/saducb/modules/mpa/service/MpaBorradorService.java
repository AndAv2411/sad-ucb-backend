package bo.edu.ucb.saducb.modules.mpa.service;

import bo.edu.ucb.saducb.common.exception.FaseNoEncontradaException;
import bo.edu.ucb.saducb.modules.alcance.entity.AlcanceObjetivo;
import bo.edu.ucb.saducb.modules.alcance.entity.EquipoEncargo;
import bo.edu.ucb.saducb.modules.alcance.entity.TiempoRecurso;
import bo.edu.ucb.saducb.modules.alcance.entity.TipoEntregable;
import bo.edu.ucb.saducb.modules.alcance.repository.AlcanceObjetivoRepository;
import bo.edu.ucb.saducb.modules.alcance.repository.EquipoEncargoRepository;
import bo.edu.ucb.saducb.modules.alcance.repository.TiempoRecursoEntregableRepository;
import bo.edu.ucb.saducb.modules.alcance.repository.TiempoRecursoRepository;
import bo.edu.ucb.saducb.modules.alcance.repository.TiempoRecursoSucursalRepository;
import bo.edu.ucb.saducb.modules.asunto.service.AsuntoClaveService;
import bo.edu.ucb.saducb.modules.ciclo.entity.CicloAuditoria;
import bo.edu.ucb.saducb.modules.ciclo.repository.CicloAuditoriaRepository;
import bo.edu.ucb.saducb.modules.conocimiento.entity.EntornoExterno;
import bo.edu.ucb.saducb.modules.conocimiento.entity.NaturalezaEntidad;
import bo.edu.ucb.saducb.modules.conocimiento.repository.EntornoExternoCompetidorRepository;
import bo.edu.ucb.saducb.modules.conocimiento.repository.EntornoExternoRepository;
import bo.edu.ucb.saducb.modules.conocimiento.repository.NaturalezaEntidadRepository;
import bo.edu.ucb.saducb.modules.evidencia.entity.ContextoEvidencia;
import bo.edu.ucb.saducb.modules.evidencia.entity.Evidencia;
import bo.edu.ucb.saducb.modules.evidencia.repository.EvidenciaRepository;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.ProyectoMiembro;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoMiembroRepository;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoRepository;
import bo.edu.ucb.saducb.modules.riesgo.entity.Materialidad;
import bo.edu.ucb.saducb.modules.programa.service.ProcedimientoService;
import bo.edu.ucb.saducb.modules.riesgo.repository.MaterialidadEspecificaRepository;
import bo.edu.ucb.saducb.modules.riesgo.repository.MaterialidadRepository;
import bo.edu.ucb.saducb.modules.riesgo.repository.RiesgoRepository;
import bo.edu.ucb.saducb.modules.riesgo.service.EvaluacionFraudeService;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MpaBorradorService {

	private final FaseRepository faseRepository;
	private final ProyectoRepository proyectoRepository;
	private final EntornoExternoRepository entornoExternoRepository;
	private final EntornoExternoCompetidorRepository entornoExternoCompetidorRepository;
	private final NaturalezaEntidadRepository naturalezaEntidadRepository;
	private final AlcanceObjetivoRepository alcanceObjetivoRepository;
	private final EquipoEncargoRepository equipoEncargoRepository;
	private final TiempoRecursoRepository tiempoRecursoRepository;
	private final TiempoRecursoSucursalRepository tiempoRecursoSucursalRepository;
	private final TiempoRecursoEntregableRepository tiempoRecursoEntregableRepository;
	private final MaterialidadRepository materialidadRepository;
	private final MaterialidadEspecificaRepository materialidadEspecificaRepository;
	private final ProcedimientoService procedimientoService;
	private final AsuntoClaveService asuntoClaveService;
	private final RiesgoRepository riesgoRepository;
	private final EvidenciaRepository evidenciaRepository;
	private final CicloAuditoriaRepository cicloAuditoriaRepository;
	private final ProyectoMiembroRepository proyectoMiembroRepository;
	private final UsuarioRepository usuarioRepository;
	private final EvaluacionFraudeService evaluacionFraudeService;
	private final MpaBorradorGenerator mpaBorradorGenerator;

	public MpaBorradorService(
			FaseRepository faseRepository,
			ProyectoRepository proyectoRepository,
			EntornoExternoRepository entornoExternoRepository,
			EntornoExternoCompetidorRepository entornoExternoCompetidorRepository,
			NaturalezaEntidadRepository naturalezaEntidadRepository,
			AlcanceObjetivoRepository alcanceObjetivoRepository,
			EquipoEncargoRepository equipoEncargoRepository,
			TiempoRecursoRepository tiempoRecursoRepository,
			TiempoRecursoSucursalRepository tiempoRecursoSucursalRepository,
			TiempoRecursoEntregableRepository tiempoRecursoEntregableRepository,
			MaterialidadRepository materialidadRepository,
			MaterialidadEspecificaRepository materialidadEspecificaRepository,
			RiesgoRepository riesgoRepository,
			ProcedimientoService procedimientoService,
			AsuntoClaveService asuntoClaveService,
			EvidenciaRepository evidenciaRepository,
			CicloAuditoriaRepository cicloAuditoriaRepository,
			ProyectoMiembroRepository proyectoMiembroRepository,
			UsuarioRepository usuarioRepository,
			EvaluacionFraudeService evaluacionFraudeService,
			MpaBorradorGenerator mpaBorradorGenerator) {
		this.faseRepository = faseRepository;
		this.proyectoRepository = proyectoRepository;
		this.entornoExternoRepository = entornoExternoRepository;
		this.entornoExternoCompetidorRepository = entornoExternoCompetidorRepository;
		this.naturalezaEntidadRepository = naturalezaEntidadRepository;
		this.alcanceObjetivoRepository = alcanceObjetivoRepository;
		this.equipoEncargoRepository = equipoEncargoRepository;
		this.tiempoRecursoRepository = tiempoRecursoRepository;
		this.tiempoRecursoSucursalRepository = tiempoRecursoSucursalRepository;
		this.tiempoRecursoEntregableRepository = tiempoRecursoEntregableRepository;
		this.materialidadRepository = materialidadRepository;
		this.materialidadEspecificaRepository = materialidadEspecificaRepository;
		this.riesgoRepository = riesgoRepository;
		this.procedimientoService = procedimientoService;
		this.asuntoClaveService = asuntoClaveService;
		this.evidenciaRepository = evidenciaRepository;
		this.cicloAuditoriaRepository = cicloAuditoriaRepository;
		this.proyectoMiembroRepository = proyectoMiembroRepository;
		this.usuarioRepository = usuarioRepository;
		this.evaluacionFraudeService = evaluacionFraudeService;
		this.mpaBorradorGenerator = mpaBorradorGenerator;
	}

	@Transactional(readOnly = true)
	public byte[] generar(Long faseId) {
		Fase fase = faseRepository.findById(faseId).orElseThrow(() -> new FaseNoEncontradaException(faseId));
		Long proyectoId = fase.getProyectoId();
		Proyecto proyecto = proyectoRepository.findById(proyectoId).orElseThrow();

		Map<String, Long> faseIdPorCodigo = faseRepository.findByProyectoIdOrderByOrden(proyectoId).stream()
				.collect(Collectors.toMap(Fase::getCodigo, Fase::getId));

		EntornoExterno entornoExterno = buscarPorCodigo(faseIdPorCodigo, "1.1", entornoExternoRepository::findByFaseId);
		List<String> competidores = entornoExterno == null
				? List.of()
				: entornoExternoCompetidorRepository.findByEntornoExternoIdOrderByOrden(entornoExterno.getId()).stream()
						.map(c -> c.getRazonSocial())
						.toList();

		NaturalezaEntidad naturalezaEntidad = buscarPorCodigo(faseIdPorCodigo, "1.2", naturalezaEntidadRepository::findByFaseId);

		AlcanceObjetivo alcanceObjetivo = buscarPorCodigo(faseIdPorCodigo, "2.1", alcanceObjetivoRepository::findByFaseId);
		List<EquipoEncargo> equipo = alcanceObjetivo == null
				? List.of()
				: equipoEncargoRepository.findByAlcanceObjetivoIdOrderByOrden(alcanceObjetivo.getId());

		TiempoRecurso tiempoRecurso = buscarPorCodigo(faseIdPorCodigo, "2.2", tiempoRecursoRepository::findByFaseId);
		List<String> sucursales = tiempoRecurso == null
				? List.of()
				: tiempoRecursoSucursalRepository.findByTiempoRecursoIdOrderByOrden(tiempoRecurso.getId()).stream()
						.map(s -> s.getNombreSucursal())
						.toList();
		List<TipoEntregable> entregables = tiempoRecurso == null
				? List.of()
				: tiempoRecursoEntregableRepository.findByTiempoRecursoId(tiempoRecurso.getId()).stream()
						.map(e -> e.getTipoEntregable())
						.toList();

		Materialidad materialidad = buscarPorCodigo(faseIdPorCodigo, "4.1", materialidadRepository::findByFaseId);

		Long fase43 = faseIdPorCodigo.get("4.3");
		List<bo.edu.ucb.saducb.modules.riesgo.entity.Riesgo> riesgos =
				fase43 == null ? List.of() : riesgoRepository.findByFaseIdOrderByCreadoEnDesc(fase43);

		Long fasePrograma = faseIdPorCodigo.get(ProcedimientoService.CODIGO_FASE);
		Long faseAsuntos = faseIdPorCodigo.get(AsuntoClaveService.CODIGO_FASE);

		long cantidadCuestionarios =
				evidenciaRepository.buscar(proyectoId, ContextoEvidencia.CUESTIONARIO_CI, null, null).size();

		List<CicloAuditoria> ciclos = cicloAuditoriaRepository.findByProyectoIdOrderByNombreAsc(proyectoId);
		Map<Long, String> nombrePorCiclo = ciclos.stream()
				.collect(Collectors.toMap(CicloAuditoria::getId, CicloAuditoria::getNombre));
		List<MpaBorradorDatos.EntendimientoCiclo> entendimientos = ciclos.stream()
				.filter(c -> c.getNarrativaProceso() != null || c.getPruebaRecorrido() != null)
				.map(c -> new MpaBorradorDatos.EntendimientoCiclo(c.getNombre(), c.getNarrativaProceso(), c.getPruebaRecorrido()))
				.toList();
		List<Evidencia> flujogramasEvidencia =
				evidenciaRepository.buscar(proyectoId, ContextoEvidencia.FLUJOGRAMA, null, null);
		List<MpaBorradorDatos.FlujogramaAnexo> flujogramas = flujogramasEvidencia.stream()
				.map(e -> new MpaBorradorDatos.FlujogramaAnexo(
						e.getNombreArchivo(), nombrePorCiclo.getOrDefault(e.getCicloId(), "sin ciclo asignado")))
				.toList();

		List<String> mapasCalorAnexo = evidenciaRepository.buscar(proyectoId, ContextoEvidencia.ANALISIS_RIESGO, null, null).stream()
				.map(Evidencia::getNombreArchivo)
				.toList();

		// V71: la declaración de independencia de cada miembro del proyecto, por nombre.
		List<ProyectoMiembro> miembros = proyectoMiembroRepository.findByProyectoId(proyectoId);
		Map<Long, String> nombrePorUsuario = usuarioRepository
				.findAllById(miembros.stream().map(ProyectoMiembro::getUsuarioId).toList()).stream()
				.collect(Collectors.toMap(Usuario::getId, Usuario::getNombre));
		List<MpaBorradorDatos.IndependenciaMiembro> independencia = miembros.stream()
				.map(m -> new MpaBorradorDatos.IndependenciaMiembro(
						nombrePorUsuario.getOrDefault(m.getUsuarioId(), ""),
						m.getRol().name(),
						m.getIndependenciaDeclaradaEn() != null,
						m.getIndependenciaSituacion()))
				.sorted(Comparator.comparing(MpaBorradorDatos.IndependenciaMiembro::nombre))
				.toList();

		// V72: los factores de riesgo de fraude marcados «Sí» y la conclusión; sin evaluación guardada, null.
		MpaBorradorDatos.Fraude fraude = null;
		if (fase43 != null) {
			var evaluacion = evaluacionFraudeService.obtener(fase43);
			if (evaluacion.version() != null) {
				fraude = new MpaBorradorDatos.Fraude(
						evaluacionFraudeService.presentes(fase43).stream()
								.map(f -> new MpaBorradorDatos.FactorPresente(f.grupoNombre(), f.texto(), f.observacion()))
								.toList(),
						evaluacion.conclusion());
			}
		}

		MpaBorradorDatos datos = new MpaBorradorDatos(
				proyecto,
				entornoExterno,
				competidores,
				naturalezaEntidad,
				alcanceObjetivo,
				equipo,
				tiempoRecurso,
				sucursales,
				entregables,
				materialidad,
				materialidad == null ? List.of() : materialidadEspecificaRepository.findByMaterialidadIdOrderByOrden(materialidad.getId()),
				riesgos,
				faseAsuntos == null ? List.of() : asuntoClaveService.listar(faseAsuntos),
				fasePrograma == null ? List.of() : procedimientoService.listar(fasePrograma),
				cantidadCuestionarios,
				flujogramas,
				mapasCalorAnexo,
				entendimientos,
				independencia,
				fraude);
		return mpaBorradorGenerator.generar(datos);
	}

	private <T> T buscarPorCodigo(Map<String, Long> faseIdPorCodigo, String codigo, Function<Long, java.util.Optional<T>> buscador) {
		Long faseId = faseIdPorCodigo.get(codigo);
		return faseId == null ? null : buscador.apply(faseId).orElse(null);
	}
}
