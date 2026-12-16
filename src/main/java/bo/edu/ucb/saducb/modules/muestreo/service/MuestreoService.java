package bo.edu.ucb.saducb.modules.muestreo.service;

import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.common.exception.ArchivoInvalidoException;
import bo.edu.ucb.saducb.common.exception.FaseNoEncontradaException;
import bo.edu.ucb.saducb.common.exception.MuestreoConfiguracionInvalidaException;
import bo.edu.ucb.saducb.common.exception.MuestreoNoEncontradoException;
import bo.edu.ucb.saducb.common.exception.SinSorteoException;
import bo.edu.ucb.saducb.modules.actividad.entity.TipoActividad;
import bo.edu.ucb.saducb.modules.actividad.service.ActividadProyectoService;
import bo.edu.ucb.saducb.modules.evidencia.entity.ContextoEvidencia;
import bo.edu.ucb.saducb.modules.evidencia.service.EvidenciaService;
import bo.edu.ucb.saducb.modules.fase.dto.FaseResponse;
import bo.edu.ucb.saducb.modules.fase.entity.EstadoFase;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.modules.muestreo.dto.EtiquetasPoblacion;
import bo.edu.ucb.saducb.modules.muestreo.dto.FilaPoblacionDto;
import bo.edu.ucb.saducb.modules.muestreo.dto.MuestreoConfiguracionRequest;
import bo.edu.ucb.saducb.modules.muestreo.dto.MuestreoConfiguracionResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.MuestreoElementoResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.MuestreoResumenResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.ObservacionesResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.PartidasEspecificasRequest;
import bo.edu.ucb.saducb.modules.muestreo.dto.PoblacionElementoResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.ColumnaFiltrable;
import bo.edu.ucb.saducb.modules.muestreo.dto.PoblacionPaginadaResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.PoblacionResumenResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.PoblacionVistaPreviaResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.PruebaMuestreoResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.ResultadoMuestreoResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.SorteoHistorialResponse;
import bo.edu.ucb.saducb.modules.muestreo.entity.Muestreo;
import bo.edu.ucb.saducb.modules.muestreo.entity.MuestreoElemento;
import bo.edu.ucb.saducb.modules.muestreo.entity.MuestreoPrueba;
import bo.edu.ucb.saducb.modules.muestreo.entity.MuestreoSorteo;
import bo.edu.ucb.saducb.modules.muestreo.entity.PoblacionElemento;
import bo.edu.ucb.saducb.modules.muestreo.entity.TipoMuestreoElemento;
import bo.edu.ucb.saducb.modules.muestreo.entity.TipoSorteo;
import bo.edu.ucb.saducb.modules.muestreo.repository.MuestreoElementoRepository;
import bo.edu.ucb.saducb.modules.muestreo.repository.MuestreoPruebaRepository;
import bo.edu.ucb.saducb.modules.muestreo.repository.MuestreoRepository;
import bo.edu.ucb.saducb.modules.muestreo.repository.MuestreoSorteoRepository;
import bo.edu.ucb.saducb.modules.muestreo.repository.PoblacionConsulta;
import bo.edu.ucb.saducb.modules.muestreo.repository.PoblacionElementoLotes;
import bo.edu.ucb.saducb.modules.muestreo.repository.PoblacionElementoRepository;
import bo.edu.ucb.saducb.modules.proyecto.entity.Moneda;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoRepository;
import bo.edu.ucb.saducb.modules.riesgo.repository.MaterialidadRepository;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Los muestreos de la sub-fase 4.2 (V39): <b>muestreo aleatorio simple de registros</b>, reproducible por semilla, como
 * el "Random Record Sampling" de CaseWare IDEA que usa el equipo de auditoría. Lo confirmaron así (2026-09-30):
 * <i>"es la semilla la base de la reproducción de la misma muestra, asumiendo que se carga el mismo universo. No hay
 * cálculos por detrás: es selección randómica. Haber insertado la selección previa de ítems específicos es ideal,
 * siempre que esos mismos ítems no vuelvan a ser tomados en cuenta en la muestra."</i>
 *
 * <p>Cada muestreo es una población (varios por sub-fase), con cuatro pasos:
 * <ol>
 *   <li>Importar la población desde un Excel. El saldo es opcional: no todos los registros lo tienen.
 *   <li>Marcar las partidas específicas, con ayuda de las observaciones (que se descargan en .txt).
 *   <li>Fijar los parámetros de IDEA: tamaño, semilla, rango de registros y si se permiten duplicados.
 *   <li>Sortear. Las partidas específicas no entran al sorteo.
 * </ol>
 * Cualquier cambio en la población, en las partidas o en un parámetro del sorteo deja sin efecto el sorteo vigente:
 * esa muestra ya no corresponde a esos datos.
 */
@Service
public class MuestreoService {

	private static final String MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
	private static final String CODIGO_MATERIALIDAD = "4.1";
	private static final String CODIGO_MUESTREO = "4.2";

	/**
	 * Los primeros bytes de un archivo OOXML —un .xlsx o un .xlsm son un ZIP por dentro—. El formato se decide por esto
	 * y no por el tipo MIME del navegador, que en Windows depende de si la máquina tiene Excel (2026-09-24).
	 */
	private static final byte[] FIRMA_ZIP = {0x50, 0x4B, 0x03, 0x04};

	/** La de un documento OLE2: un Excel 97-2003 (.xls), que esta vía no lee. Sirve para decirlo con precisión. */
	private static final byte[] FIRMA_OLE2 = {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0};

	private final MuestreoRepository muestreoRepository;
	private final PoblacionElementoRepository poblacionElementoRepository;
	private final MuestreoElementoRepository muestreoElementoRepository;
	private final MuestreoPruebaRepository muestreoPruebaRepository;
	private final MuestreoSorteoRepository muestreoSorteoRepository;
	private final UsuarioRepository usuarioRepository;
	private final FaseRepository faseRepository;
	private final FaseService faseService;
	private final ProyectoRepository proyectoRepository;
	private final MaterialidadRepository materialidadRepository;
	private final EvidenciaService evidenciaService;
	private final PoblacionExcelParser poblacionExcelParser;
	private final PoblacionElementoLotes poblacionElementoLotes;
	private final PoblacionConsulta poblacionConsulta;
	private final ActividadProyectoService actividadService;
	private final long maxTamanoBytes;

	@PersistenceContext
	private EntityManager entityManager;

	public MuestreoService(
			MuestreoRepository muestreoRepository,
			PoblacionElementoRepository poblacionElementoRepository,
			MuestreoElementoRepository muestreoElementoRepository,
			MuestreoPruebaRepository muestreoPruebaRepository,
			MuestreoSorteoRepository muestreoSorteoRepository,
			UsuarioRepository usuarioRepository,
			FaseRepository faseRepository,
			FaseService faseService,
			ProyectoRepository proyectoRepository,
			MaterialidadRepository materialidadRepository,
			EvidenciaService evidenciaService,
			PoblacionExcelParser poblacionExcelParser,
			PoblacionElementoLotes poblacionElementoLotes,
			PoblacionConsulta poblacionConsulta,
			ActividadProyectoService actividadService,
			@Value("${sad-ucb.storage.max-tamano-bytes}") long maxTamanoBytes) {
		this.muestreoRepository = muestreoRepository;
		this.poblacionElementoRepository = poblacionElementoRepository;
		this.muestreoElementoRepository = muestreoElementoRepository;
		this.muestreoPruebaRepository = muestreoPruebaRepository;
		this.muestreoSorteoRepository = muestreoSorteoRepository;
		this.usuarioRepository = usuarioRepository;
		this.faseRepository = faseRepository;
		this.faseService = faseService;
		this.proyectoRepository = proyectoRepository;
		this.materialidadRepository = materialidadRepository;
		this.evidenciaService = evidenciaService;
		this.poblacionExcelParser = poblacionExcelParser;
		this.poblacionElementoLotes = poblacionElementoLotes;
		this.poblacionConsulta = poblacionConsulta;
		this.actividadService = actividadService;
		this.maxTamanoBytes = maxTamanoBytes;
	}

	// --- Los muestreos de la sub-fase ----------------------------------------------------------------

	@Transactional(readOnly = true)
	public List<MuestreoResumenResponse> listar(Long faseId) {
		return muestreoRepository.findByFaseIdOrderByCreadoEnAscIdAsc(faseId).stream()
				.map(m -> new MuestreoResumenResponse(
						m.getId(), m.getNombre(), m.getPoblacionNombre(), m.getTotalRegistrosPoblacion(),
						m.getTotalMontoPoblacion(), m.getTamanoMuestra(), m.getEjecutadoEn()))
				.toList();
	}

	@Transactional
	public MuestreoConfiguracionResponse crear(Long faseId, String nombre) {
		Fase fase = faseRepository.findById(faseId).orElseThrow(() -> new FaseNoEncontradaException(faseId));
		if (!CODIGO_MUESTREO.equals(fase.getCodigo())) {
			throw new CampoInvalidoException("faseId", "los muestreos son de la sub-fase 4.2");
		}
		faseService.registrarEdicion(faseId);
		Muestreo m = new Muestreo();
		m.setFaseId(faseId);
		m.setNombre(nombre.strip());
		m = muestreoRepository.saveAndFlush(m);
		entityManager.refresh(m);
		return responder(m);
	}

	/** Borra el muestreo con su población y su muestra. El Excel importado sigue en las evidencias de la sub-fase. */
	@Transactional
	public void eliminar(Long muestreoId) {
		Muestreo m = obtener(muestreoId);
		faseService.registrarEdicion(m.getFaseId());
		actividadService.registrarEnFase(m.getFaseId(), TipoActividad.MUESTREO_BORRADO, "muestreo", m.getNombre());
		muestreoElementoRepository.deleteByMuestreoId(muestreoId);
		poblacionElementoRepository.deleteByMuestreoId(muestreoId);
		muestreoRepository.delete(m);
	}

	// --- Población ---------------------------------------------------------------------------------

	public PoblacionVistaPreviaResponse vistaPrevia(MultipartFile archivo, Integer hoja, Integer desdeFila) {
		return poblacionExcelParser.previsualizar(leerPoblacion(archivo).xlsx(), hoja, desdeFila);
	}

	/**
	 * Importar reemplaza la población entera, las partidas específicas y el sorteo. Los registros se numeran en el orden
	 * en que vienen (1..N): ese es el número de registro del sorteo, como en IDEA.
	 */
	@Transactional
	public PoblacionResumenResponse importarPoblacion(
			Long muestreoId,
			MultipartFile archivo,
			String nombrePoblacion,
			Integer hoja,
			int filaHeader,
			Integer colNumeroFila,
			Integer colCodigo,
			Integer colCliente,
			Integer colSaldo,
			Long usuarioId) {
		if (filaHeader < 1) {
			throw new CampoInvalidoException("filaHeader", "la fila de la cabecera empieza en 1");
		}
		Muestreo muestreo = obtener(muestreoId);
		faseService.registrarEdicion(muestreo.getFaseId());
		if (colNumeroFila == null && colCodigo == null && colCliente == null && colSaldo == null) {
			throw new ArchivoInvalidoException("Indica al menos una columna de la población: número, código, cliente o saldo.");
		}
		ArchivoPoblacion leido = leerPoblacion(archivo);
		byte[] contenido = leido.xlsx();
		PoblacionExcelParser.ResultadoParseo resultado = poblacionExcelParser.parsearConMapeo(
				contenido, hoja, filaHeader, colNumeroFila, colCodigo, colCliente, colSaldo);
		List<FilaPoblacionDto> filas = resultado.filas();
		if (filas.isEmpty() && !resultado.filasNotas().isEmpty()) {
			throw new ArchivoInvalidoException("Todas las filas parecen notas, no registros: revisa que la fila de la cabecera "
					+ "y las columnas elegidas (sobre todo la del número y la del código) sean las correctas.");
		}
		if (filas.isEmpty()) {
			throw new ArchivoInvalidoException("El archivo no contiene filas de datos válidas");
		}

		// El MIME que se guarda es el canónico, no el del navegador: el contenido ya está verificado.
		evidenciaService.subir(
				leido.original(), archivo.getOriginalFilename(), leido.mime(), muestreo.getFaseId(),
				ContextoEvidencia.POBLACION_MUESTREO, null, usuarioId);

		String nombre = (nombrePoblacion == null || nombrePoblacion.isBlank()) ? archivo.getOriginalFilename() : nombrePoblacion.strip();
		BigDecimal totalMonto = PoblacionExcelParser.sumarSaldos(filas);
		muestreo.setPoblacionNombre(nombre.length() > 150 ? nombre.substring(0, 150) : nombre);
		muestreo.setTotalRegistrosPoblacion(filas.size());
		muestreo.setTotalMontoPoblacion(totalMonto);
		// Un rango de la población anterior no tiene por qué valer para esta.
		muestreo.setRegistroDesde(null);
		muestreo.setRegistroHasta(null);
		// V42: las columnas del Excel y cuál cumple cada papel, para mostrarlas con su nombre.
		muestreo.setColumnasPoblacion(resultado.columnas());
		// V45: qué columnas son numéricas, para ofrecer en cada una los filtros que tienen sentido.
		muestreo.setColumnasNumericasPoblacion(FiltrosDePoblacion.columnasNumericas(
				resultado.columnas(), filas.stream().map(FilaPoblacionDto::datos).toList()));
		Map<String, Integer> mapeo = new HashMap<>();
		// En las columnas que se guardan, no en las del Excel: una vacía sin nombre se deja afuera (2026-10-09).
		mapeo.put("numero", resultado.indiceDe(colNumeroFila));
		mapeo.put("codigo", resultado.indiceDe(colCodigo));
		mapeo.put("descripcion", resultado.indiceDe(colCliente));
		mapeo.put("importe", resultado.indiceDe(colSaldo));
		muestreo.setMapeoPoblacion(mapeo);
		olvidarSorteo(muestreo);
		muestreoRepository.save(muestreo);

		poblacionElementoRepository.deleteByMuestreoId(muestreoId);
		poblacionElementoLotes.insertar(muestreoId, filas);
		actividadService.registrarEnFase(muestreo.getFaseId(), TipoActividad.POBLACION_IMPORTADA,
				"muestreo", muestreo.getNombre(), "registros", filas.size());

		return new PoblacionResumenResponse(
				muestreo.getPoblacionNombre(),
				muestreo.getTotalRegistrosPoblacion(),
				muestreo.getTotalMontoPoblacion(),
				colSaldo == null ? 0 : (int) filas.stream().filter(f -> f.saldo() == null).count(),
				resultado.filasNoDatos(),
				(int) filas.stream().filter(f -> f.saldo() != null && f.saldo().signum() < 0).count(),
				(int) filas.stream().filter(f -> f.saldo() != null && f.saldo().signum() == 0).count(),
				resultado.filasTotales(),
				resultado.filasOcultas(),
				resultado.valoresRecortados(),
				resultado.celdasCompletadas(),
				resultado.filasNotas(),
				resultado.saldosIlegibles());
	}

	/** Largo máximo del texto de búsqueda: lo que entra en un código o una descripción, con margen. */
	private static final int MAX_BUSQUEDA_POBLACION = 100;

	/**
	 * La población para mostrar, buscada, filtrada y ordenada (2026-10-02, B6 del Dr. Mendoza: «filtrar y ordenar la
	 * población»). {@code buscar} busca en el código y la descripción sin distinguir mayúsculas, y si es un número
	 * también el registro con ese número. {@code ordenarPor} es la clave de una columna —{@code posicion} si no viene—
	 * y {@code filtros}, condiciones {@code columna:modo:valor} que se combinan con Y (ver {@link FiltrosDePoblacion}).
	 * Solo cambian la vista: el sorteo siempre usa el número de registro.
	 */
	@Transactional(readOnly = true)
	public PoblacionPaginadaResponse obtenerPoblacion(
			Long muestreoId,
			String buscar,
			boolean soloPartidas,
			String ordenarPor,
			Sort.Direction direccion,
			List<String> filtros,
			Pageable pageable) {
		Muestreo m = obtener(muestreoId);
		List<String> columnas = m.getColumnasPoblacion();
		List<Boolean> numericas = m.getColumnasNumericasPoblacion();
		String texto = buscar == null ? "" : buscar.strip();
		if (texto.length() > MAX_BUSQUEDA_POBLACION) texto = texto.substring(0, MAX_BUSQUEDA_POBLACION);
		ColumnaFiltrable orden = FiltrosDePoblacion.columna(
				ordenarPor == null || ordenarPor.isBlank() ? "posicion" : ordenarPor, columnas, numericas, "ordenarPor");
		PoblacionConsulta.Pagina pagina = poblacionConsulta.buscar(new PoblacionConsulta.Pedido(
				muestreoId,
				soloPartidas,
				texto,
				FiltrosDePoblacion.leer(filtros, columnas, numericas),
				orden,
				direccion == Sort.Direction.DESC,
				pageable.getPageNumber(),
				pageable.getPageSize()));
		int tamano = Math.max(1, pageable.getPageSize());
		return new PoblacionPaginadaResponse(
				pagina.elementos(),
				pageable.getPageNumber(),
				(int) ((pagina.total() + tamano - 1) / tamano),
				pagina.total(),
				m.getPoblacionNombre(),
				m.getTotalRegistrosPoblacion(),
				m.getTotalMontoPoblacion(),
				columnas,
				EtiquetasPoblacion.de(m),
				poblacionElementoRepository.countByMuestreoIdAndSeleccionadoTrue(muestreoId),
				numericas);
	}

	/**
	 * Reemplazo completo del conjunto de partidas específicas. Cambia qué registros pueden salir en el sorteo —una
	 * partida específica no vuelve a entrar—, así que deja sin efecto el sorteo vigente.
	 */
	@Transactional
	public void actualizarPartidasEspecificas(Long muestreoId, PartidasEspecificasRequest request) {
		Muestreo m = obtener(muestreoId);
		faseService.registrarEdicion(m.getFaseId());
		Set<Long> ids = new HashSet<>(request.poblacionElementoIds());
		List<PoblacionElemento> todos = poblacionElementoRepository.findByMuestreoIdOrderByPosicion(muestreoId);
		todos.forEach(e -> e.setSeleccionado(ids.contains(e.getId())));
		poblacionElementoRepository.saveAll(todos);
		olvidarSorteo(m);
		muestreoRepository.save(m);
	}

	// --- Observaciones ------------------------------------------------------------------------------

	@Transactional(readOnly = true)
	public ObservacionesResponse observaciones(Long muestreoId) {
		Muestreo m = obtener(muestreoId);
		List<PoblacionElemento> registros = poblacionElementoRepository.findByMuestreoIdOrderByPosicion(muestreoId);
		BigDecimal materialidad = materialidadDeEjecucion(m.getFaseId());
		List<ObservacionesResponse.Grupo> grupos = ObservacionesPoblacion.revisar(registros, materialidad, columnasDe(m)).stream()
				.map(g -> new ObservacionesResponse.Grupo(
						g.clave(), g.titulo(), g.sugerencia(), g.registros().size(),
						(int) g.registros().stream().filter(PoblacionElemento::isSeleccionado).count()))
				.toList();
		return new ObservacionesResponse(
				materialidad, registros.size(), grupos, ObservacionesPoblacion.contarImportesSinCentavos(registros));
	}

	/** El detalle de las observaciones, registro por registro, para descargar en .txt (pedido de auditoría). */
	@Transactional(readOnly = true)
	public String observacionesTexto(Long muestreoId) {
		Muestreo m = obtener(muestreoId);
		List<PoblacionElemento> registros = poblacionElementoRepository.findByMuestreoIdOrderByPosicion(muestreoId);
		return ObservacionesPoblacion.comoTexto(
				m.getNombre(),
				m.getPoblacionNombre(),
				registros,
				m.getTotalMontoPoblacion(),
				materialidadDeEjecucion(m.getFaseId()),
				simboloMoneda(m.getFaseId()),
				OffsetDateTime.now(),
				columnasDe(m));
	}

	/** Los nombres del Excel para las observaciones, o los de siempre si la población es anterior a V42. */
	private static ObservacionesPoblacion.Columnas columnasDe(Muestreo m) {
		EtiquetasPoblacion e = EtiquetasPoblacion.de(m);
		if (e == null) {
			return ObservacionesPoblacion.Columnas.deSiempre();
		}
		return new ObservacionesPoblacion.Columnas(
				e.descripcion(), e.importe(), EtiquetasPoblacion.tieneImporte(m), e.numero());
	}

	/** La fila completa del Excel de cada registro de la muestra, por su número de registro (V42). */
	private Map<Integer, List<Object>> datosPorPosicion(Long muestreoId, List<MuestreoElemento> muestra) {
		Map<Integer, List<Object>> datos = new HashMap<>();
		if (muestra.isEmpty()) {
			return datos;
		}
		Set<Integer> posiciones = muestra.stream().map(MuestreoElemento::getPosicion).collect(Collectors.toSet());
		for (PoblacionElemento p : poblacionElementoRepository.findByMuestreoIdAndPosicionIn(muestreoId, posiciones)) {
			datos.put(p.getPosicion(), p.getDatos());
		}
		return datos;
	}

	// --- Configuración y sorteo ---------------------------------------------------------------------

	@Transactional(readOnly = true)
	public MuestreoConfiguracionResponse obtenerConfiguracion(Long muestreoId) {
		return responder(obtener(muestreoId));
	}

	@Transactional
	public MuestreoConfiguracionResponse actualizarConfiguracion(Long muestreoId, MuestreoConfiguracionRequest r) {
		Muestreo m = obtener(muestreoId);
		faseService.registrarEdicion(m.getFaseId());
		if (r.version() != null && !Objects.equals(r.version(), m.getActualizadoEn())) {
			throw new OptimisticLockingFailureException("La versión enviada para el muestreo " + muestreoId + " no coincide.");
		}
		if (r.registroDesde() != null && r.registroHasta() != null && r.registroDesde() > r.registroHasta()) {
			throw new MuestreoConfiguracionInvalidaException(
					"El registro inicial (" + r.registroDesde() + ") no puede ser mayor que el final (" + r.registroHasta() + ").");
		}
		// Con la población ya importada, el rango tiene que caber en ella (2026-10-08): antes se aceptaba y recién fallaba
		// al sortear, con un mensaje que no decía por qué. Sin población no se sabe todavía; al importar se reinicia.
		Integer total = m.getTotalRegistrosPoblacion();
		if (total != null && total > 0) {
			validarRangoEnLaPoblacion(r.registroDesde(), r.registroHasta(), total);
		}
		boolean duplicados = Boolean.TRUE.equals(r.permitirDuplicados());
		boolean cambiaElSorteo = !Objects.equals(r.tamanoMuestra(), m.getTamanoMuestra())
				|| !Objects.equals(r.semilla(), m.getSemilla())
				|| !Objects.equals(r.registroDesde(), m.getRegistroDesde())
				|| !Objects.equals(r.registroHasta(), m.getRegistroHasta())
				|| duplicados != m.isPermitirDuplicados();

		m.setNombre(r.nombre().strip());
		m.setFinalidadPrueba(r.finalidadPrueba());
		m.setCuentaExaminada(r.cuentaExaminada());
		m.setObjetivoPrueba(r.objetivoPrueba());
		m.setPoblacionProbada(r.poblacionProbada());
		m.setUnidadMuestreo(r.unidadMuestreo());
		m.setProcedimiento(r.procedimiento());
		m.setDefinicionError(r.definicionError());
		m.setJustificacion(r.justificacion());
		m.setTamanoMuestra(r.tamanoMuestra());
		m.setSemilla(r.semilla());
		m.setRegistroDesde(r.registroDesde());
		m.setRegistroHasta(r.registroHasta());
		m.setPermitirDuplicados(duplicados);
		// Cambiar la ficha no cambia la muestra; cambiar un parámetro, sí.
		if (cambiaElSorteo) {
			olvidarSorteo(m);
		}
		m = muestreoRepository.saveAndFlush(m);
		// Releer: Postgres redondea actualizado_en a microsegundos, y la versión devuelta es la que compara el próximo PUT.
		entityManager.refresh(m);
		return responder(m);
	}

	/**
	 * El sorteo. Sin semilla, se genera una y queda guardada: es lo que después permite reproducirlo. Entran los
	 * registros del rango que no son partida específica; las partidas específicas van a la muestra aparte, todas.
	 */
	@Transactional
	public ResultadoMuestreoResponse ejecutar(Long muestreoId) {
		Muestreo m = obtener(muestreoId);
		faseService.registrarEdicion(m.getFaseId());
		ParaSortear datos = paraSortear(m);
		validarJustificacion(m);
		if (m.getSemilla() == null) {
			m.setSemilla(SorteoAleatorio.nuevaSemilla());
		}

		List<PoblacionElemento> sorteados = SorteoAleatorio.seleccionar(
				datos.elegibles(), PoblacionElemento::getPosicion, m.getTamanoMuestra(), m.getSemilla(), m.isPermitirDuplicados());

		muestreoElementoRepository.deleteByMuestreoId(muestreoId);
		List<MuestreoElemento> muestra = new ArrayList<>();
		datos.todos().stream()
				.filter(PoblacionElemento::isSeleccionado)
				.forEach(e -> muestra.add(new MuestreoElemento(muestreoId, TipoMuestreoElemento.PARTIDA_ESPECIFICA, e)));
		sorteados.forEach(e -> muestra.add(new MuestreoElemento(muestreoId, TipoMuestreoElemento.ALEATORIO, e)));
		muestreoElementoRepository.saveAll(muestra);

		m.setEjecutadoEn(OffsetDateTime.now());
		muestreoRepository.save(m);
		registrarEnHistorial(m, datos, TipoSorteo.MUESTRA, m.getSemilla(),
				sorteados.stream().map(PoblacionElemento::getPosicion).toList());
		actividadService.registrarEnFase(m.getFaseId(), TipoActividad.MUESTRA_SORTEADA,
				"muestreo", m.getNombre(), "tamano", m.getTamanoMuestra(), "semilla", m.getSemilla());
		return resultado(muestreoId);
	}

	/** La población y los registros que pueden salir, validados: lo mismo para la muestra que para una prueba. */
	private record ParaSortear(List<PoblacionElemento> todos, List<PoblacionElemento> elegibles) {
	}

	private ParaSortear paraSortear(Muestreo m) {
		Long muestreoId = m.getId();
		List<PoblacionElemento> todos = poblacionElementoRepository.findByMuestreoIdOrderByPosicion(muestreoId);
		if (todos.isEmpty()) {
			throw new MuestreoConfiguracionInvalidaException("Primero hay que importar la población de este muestreo.");
		}
		if (m.getTamanoMuestra() == null) {
			throw new MuestreoConfiguracionInvalidaException("Falta el tamaño de la muestra: cuántos registros sortear.");
		}
		int desde = m.getRegistroDesde() == null ? 1 : m.getRegistroDesde();
		int hasta = m.getRegistroHasta() == null ? todos.size() : m.getRegistroHasta();
		validarRangoEnLaPoblacion(m.getRegistroDesde(), m.getRegistroHasta(), todos.size());
		List<PoblacionElemento> elegibles = elegibles(todos, desde, hasta);
		if (!m.isPermitirDuplicados() && m.getTamanoMuestra() > elegibles.size()) {
			throw new MuestreoConfiguracionInvalidaException(
					"Se piden " + m.getTamanoMuestra() + " registros y en el rango hay " + elegibles.size()
							+ " que pueden salir (sin contar las partidas específicas). Baja el tamaño, amplía el rango o "
							+ "permite duplicados.");
		}
		if (m.isPermitirDuplicados() && elegibles.isEmpty()) {
			throw new MuestreoConfiguracionInvalidaException(
					"En el rango no queda ningún registro que pueda salir: todos son partidas específicas.");
		}
		return new ParaSortear(todos, elegibles);
	}

	// --- Sorteo de prueba (B6, V47) ------------------------------------------------------------------

	/**
	 * Un sorteo de prueba: los mismos parámetros que la muestra (tamaño, rango, duplicados, partidas específicas) con
	 * otra semilla —o la misma, para comprobar que se reproduce—, sin tocar la muestra (B6 del Dr. Mendoza; decisión del
	 * autor: la prueba se guarda y la siguiente la reemplaza). Sin semilla, se genera una.
	 *
	 * <p>No toca la fila del muestreo, así que su versión no cambia y nadie se lleva un «Conflicto de edición» por
	 * haber probado. Probar no es contenido de la sub-fase: no la pasa a «En proceso», pero tampoco se puede en una
	 * revisada o aprobada, como cualquier escritura.
	 */
	@Transactional
	public PruebaMuestreoResponse ejecutarPrueba(Long muestreoId, Long semilla) {
		Muestreo m = obtener(muestreoId);
		faseService.validarNoAprobada(m.getFaseId());
		ParaSortear datos = paraSortear(m);
		long semillaPrueba = semilla != null ? semilla : SorteoAleatorio.nuevaSemilla();
		List<Integer> posiciones = SorteoAleatorio.seleccionar(
						datos.elegibles(), PoblacionElemento::getPosicion, m.getTamanoMuestra(), semillaPrueba, m.isPermitirDuplicados())
				.stream()
				.map(PoblacionElemento::getPosicion)
				.toList();
		MuestreoPrueba prueba = muestreoPruebaRepository.findById(muestreoId)
				.orElseGet(() -> new MuestreoPrueba(muestreoId, semillaPrueba, posiciones, OffsetDateTime.now()));
		prueba.setSemilla(semillaPrueba);
		prueba.setPosiciones(new ArrayList<>(posiciones));
		prueba.setEjecutadoEn(OffsetDateTime.now());
		muestreoPruebaRepository.save(prueba);
		registrarEnHistorial(m, datos, TipoSorteo.PRUEBA, semillaPrueba, posiciones);
		return prueba(muestreoId);
	}

	// --- Historial de sorteos (V75, sugerencia del tribunal) -----------------------------------------

	/** Lo mínimo para que la justificación diga algo: lo mismo que se pide para aceptar una sugerencia de la IA, y más. */
	public static final int MINIMO_JUSTIFICACION = 20;

	/**
	 * Antes de sortear, el estudiante explica por qué eligió ese tamaño (sugerencia del tribunal, 2026-12-10). Se valida
	 * al sortear y no al guardar: guardar a medias sigue permitido, y los muestreos de antes no quedan inválidos.
	 */
	private static void validarJustificacion(Muestreo m) {
		String j = m.getJustificacion() == null ? "" : m.getJustificacion().strip();
		if (j.length() < MINIMO_JUSTIFICACION) {
			throw new MuestreoConfiguracionInvalidaException(
					"Antes de sortear, explica en la justificación por qué elegiste ese tamaño de muestra (al menos "
							+ MINIMO_JUSTIFICACION + " caracteres).");
		}
	}

	/** Deja el sorteo en el historial, con los parámetros copiados tal como están ahora. */
	private void registrarEnHistorial(Muestreo m, ParaSortear datos, TipoSorteo tipo, long semilla, List<Integer> posiciones) {
		MuestreoSorteo s = new MuestreoSorteo();
		s.setMuestreoId(m.getId());
		s.setTipo(tipo);
		s.setSemilla(semilla);
		s.setTamanoMuestra(m.getTamanoMuestra());
		s.setRegistroDesde(m.getRegistroDesde() == null ? 1 : m.getRegistroDesde());
		s.setRegistroHasta(m.getRegistroHasta() == null ? datos.todos().size() : m.getRegistroHasta());
		s.setPermitirDuplicados(m.isPermitirDuplicados());
		s.setPartidasEspecificas((int) datos.todos().stream().filter(PoblacionElemento::isSeleccionado).count());
		s.setRegistrosPoblacion(datos.todos().size());
		s.setPosiciones(new ArrayList<>(posiciones));
		String justificacion = m.getJustificacion() == null ? null : m.getJustificacion().strip();
		s.setJustificacion(justificacion == null || justificacion.isEmpty() ? null : justificacion);
		s.setUsuarioId(usuarioAutenticado());
		s.setEjecutadoEn(tipo == TipoSorteo.MUESTRA ? m.getEjecutadoEn() : OffsetDateTime.now());
		muestreoSorteoRepository.save(s);
	}

	/**
	 * Todos los sorteos del muestreo, del más reciente al más antiguo: los que dieron una muestra y los de prueba. El
	 * vigente es el último «Sortear», si la muestra sigue en pie (un cambio de parámetros la deja sin efecto).
	 */
	@Transactional(readOnly = true)
	public List<SorteoHistorialResponse> historial(Long muestreoId) {
		Muestreo m = obtener(muestreoId);
		List<MuestreoSorteo> sorteos = muestreoSorteoRepository.findByMuestreoIdOrderByEjecutadoEnDescIdDesc(muestreoId);
		Map<Long, String> nombres = usuarioRepository
				.findAllById(sorteos.stream().map(MuestreoSorteo::getUsuarioId).filter(Objects::nonNull).distinct().toList())
				.stream()
				.collect(Collectors.toMap(Usuario::getId, Usuario::getNombre));
		Long vigente = m.getEjecutadoEn() == null
				? null
				: sorteos.stream().filter(s -> s.getTipo() == TipoSorteo.MUESTRA).map(MuestreoSorteo::getId).findFirst().orElse(null);
		return sorteos.stream()
				.map(s -> new SorteoHistorialResponse(
						s.getId(),
						s.getTipo(),
						Objects.equals(s.getId(), vigente),
						s.getEjecutadoEn(),
						s.getUsuarioId() == null ? null : nombres.get(s.getUsuarioId()),
						s.getSemilla(),
						s.getTamanoMuestra(),
						s.getRegistroDesde(),
						s.getRegistroHasta(),
						s.isPermitirDuplicados(),
						s.getPartidasEspecificas(),
						s.getRegistrosPoblacion(),
						s.getPosiciones(),
						s.getJustificacion()))
				.toList();
	}

	private static Long usuarioAutenticado() {
		Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
		if (autenticacion != null && autenticacion.getPrincipal() instanceof CustomUserDetails usuario) {
			return usuario.getUsuario().getId();
		}
		return null;
	}

	/** El sorteo de prueba guardado, comparado con la muestra; vacío si no hay. */
	@Transactional(readOnly = true)
	public PruebaMuestreoResponse prueba(Long muestreoId) {
		Muestreo m = obtener(muestreoId);
		List<MuestreoElemento> muestra = m.getEjecutadoEn() == null
				? List.of()
				: muestreoElementoRepository.findByMuestreoIdOrderByTipoDescPosicionAscIdAsc(muestreoId);
		int partidas = (int) poblacionElementoRepository.findByMuestreoIdOrderByPosicion(muestreoId).stream()
				.filter(PoblacionElemento::isSeleccionado)
				.count();
		List<Integer> deLaMuestra = muestra.stream()
				.filter(e -> e.getTipo() == TipoMuestreoElemento.ALEATORIO)
				.map(MuestreoElemento::getPosicion)
				.toList();
		MuestreoPrueba prueba = muestreoPruebaRepository.findById(muestreoId).orElse(null);
		if (prueba == null) {
			return new PruebaMuestreoResponse(
					null, null, m.getSemilla(), false, m.getTamanoMuestra(), partidas, List.of(), null,
					deLaMuestra.size(), m.getColumnasPoblacion(), EtiquetasPoblacion.de(m));
		}

		// Los registros de la prueba, armados como los de la muestra para mostrarlos igual (sin guardarlos).
		Map<Integer, PoblacionElemento> porPosicion = new HashMap<>();
		poblacionElementoRepository.findByMuestreoIdAndPosicionIn(muestreoId, new HashSet<>(prueba.getPosiciones()))
				.forEach(p -> porPosicion.put(p.getPosicion(), p));
		List<MuestreoElemento> sorteados = prueba.getPosiciones().stream()
				.map(porPosicion::get)
				.filter(Objects::nonNull)
				.map(p -> new MuestreoElemento(muestreoId, TipoMuestreoElemento.ALEATORIO, p))
				.toList();
		Map<Integer, List<Object>> datos = datosPorPosicion(muestreoId, sorteados);
		List<MuestreoElementoResponse> elementos = sorteados.stream()
				.map(e -> MuestreoElementoResponse.desde(e, datos.get(e.getPosicion())))
				.toList();

		return new PruebaMuestreoResponse(
				prueba.getEjecutadoEn(),
				prueba.getSemilla(),
				m.getSemilla(),
				Objects.equals(prueba.getSemilla(), m.getSemilla()),
				m.getTamanoMuestra(),
				partidas,
				elementos,
				m.getEjecutadoEn() == null ? null : coincidencias(prueba.getPosiciones(), deLaMuestra),
				deLaMuestra.size(),
				m.getColumnasPoblacion(),
				EtiquetasPoblacion.de(m));
	}

	/** Cuántos de la prueba están también en la muestra, contando repeticiones (intersección de multiconjuntos). */
	public static int coincidencias(List<Integer> prueba, List<Integer> muestra) {
		Map<Integer, Integer> disponibles = new HashMap<>();
		muestra.forEach(p -> disponibles.merge(p, 1, Integer::sum));
		int coinciden = 0;
		for (Integer p : prueba) {
			Integer quedan = disponibles.get(p);
			if (quedan != null && quedan > 0) {
				coinciden++;
				disponibles.put(p, quedan - 1);
			}
		}
		return coinciden;
	}

	@Transactional(readOnly = true)
	public ResultadoMuestreoResponse resultado(Long muestreoId) {
		Muestreo m = obtener(muestreoId);
		List<MuestreoElemento> muestra = m.getEjecutadoEn() == null
				? List.of()
				: muestreoElementoRepository.findByMuestreoIdOrderByTipoDescPosicionAscIdAsc(muestreoId);
		Map<Integer, List<Object>> datos = datosPorPosicion(muestreoId, muestra);
		List<MuestreoElementoResponse> elementos = muestra.stream()
				.map(e -> MuestreoElementoResponse.desde(e, datos.get(e.getPosicion())))
				.toList();
		int total = m.getTotalRegistrosPoblacion() == null ? 0 : m.getTotalRegistrosPoblacion();
		return new ResultadoMuestreoResponse(
				m.getEjecutadoEn(),
				m.getSemilla(),
				m.getTamanoMuestra(),
				m.getRegistroDesde() == null ? 1 : m.getRegistroDesde(),
				m.getRegistroHasta() == null ? total : m.getRegistroHasta(),
				m.isPermitirDuplicados(),
				(int) elementos.stream().filter(e -> e.tipo() == TipoMuestreoElemento.PARTIDA_ESPECIFICA).count(),
				(int) elementos.stream().filter(e -> e.tipo() == TipoMuestreoElemento.ALEATORIO).count(),
				elementos,
				m.getColumnasPoblacion(),
				EtiquetasPoblacion.de(m));
	}

	/** Un archivo generado al vuelo, con el nombre con que se descarga. */
	public record ArchivoGenerado(String nombre, byte[] contenido) {
	}

	/**
	 * El resultado del sorteo vigente como papel de trabajo en Excel (pedido de auditoría, 2026-09-30): parámetros,
	 * firmas de la sub-fase, la muestra, la ficha de la prueba y la población con lo que salió marcado. Se genera al
	 * vuelo y no se guarda: siempre corresponde al sorteo vigente. 409 si no hay sorteo.
	 */
	@Transactional(readOnly = true)
	public ArchivoGenerado resultadoExcel(Long muestreoId) {
		Muestreo m = obtener(muestreoId);
		if (m.getEjecutadoEn() == null) {
			throw new SinSorteoException(muestreoId);
		}
		FaseResponse fase = faseService.obtener(m.getFaseId());
		Proyecto proyecto = proyectoRepository.findById(fase.proyectoId()).orElseThrow();
		ResultadoMuestreoExcel.Contexto contexto = new ResultadoMuestreoExcel.Contexto(
				proyecto.getNombre(),
				proyecto.getRazonSocial(),
				proyecto.getPeriodo(),
				proyecto.getMoneda() == Moneda.USD ? "US$" : "Bs",
				etiquetaEstado(fase.estado()),
				new ResultadoMuestreoExcel.Firma(fase.preparadoPorNombre(), fase.preparadoEn()),
				new ResultadoMuestreoExcel.Firma(fase.revisadoPorNombre(), fase.revisadoEn()),
				new ResultadoMuestreoExcel.Firma(fase.aprobadoPorNombre(), fase.aprobadoEn()));
		byte[] contenido = ResultadoMuestreoExcel.generar(
				contexto,
				m,
				muestreoElementoRepository.findByMuestreoIdOrderByTipoDescPosicionAscIdAsc(muestreoId),
				poblacionElementoRepository.findByMuestreoIdOrderByPosicion(muestreoId),
				OffsetDateTime.now());
		// La fila completa sale de la población (V42): ResultadoMuestreoExcel la busca por número de registro.
		return new ArchivoGenerado("Muestreo - " + nombreDeArchivo(m.getNombre()) + ".xlsx", contenido);
	}

	/** Las etiquetas de la pantalla (en pasado, como los botones), para que el Excel diga lo mismo. */
	private static String etiquetaEstado(EstadoFase estado) {
		if (estado == null) {
			return "Por iniciar";
		}
		return switch (estado) {
			case EN_PROCESO -> "En proceso";
			case PREPARADO -> "Preparado";
			case REVISADO -> "Revisado";
			case APROBADO -> "Aprobado";
			case OBSERVADO -> "Observado";
		};
	}

	/** Sin los caracteres que Windows no admite en un nombre de archivo. */
	private static String nombreDeArchivo(String nombre) {
		String limpio = nombre.replaceAll("[\\\\/:*?\"<>|]", "-").strip();
		return limpio.isEmpty() ? "resultado" : limpio;
	}

	// --- Apoyo --------------------------------------------------------------------------------------

	/**
	 * El rango usa el número de registro del sistema («Reg.», 1..N en el orden del archivo), no un número propio del
	 * Excel (un N° de factura): el mensaje lo dice, porque es la confusión más probable.
	 */
	private static void validarRangoEnLaPoblacion(Integer desde, Integer hasta, int total) {
		if (desde != null && desde > total) {
			throw new MuestreoConfiguracionInvalidaException("El registro inicial (" + desde + ") pasa del último de la "
					+ "población (" + total + "). El rango usa el número de registro de la tabla («Reg.», del 1 al " + total
					+ "), no un número propio del Excel.");
		}
		if (hasta != null && hasta > total) {
			throw new MuestreoConfiguracionInvalidaException("El registro final (" + hasta + ") pasa del último de la "
					+ "población (" + total + "). El rango usa el número de registro de la tabla («Reg.», del 1 al " + total
					+ "), no un número propio del Excel.");
		}
	}

	/** Los que pueden salir: en el rango y sin ser partida específica, en el orden de la población. */
	private static List<PoblacionElemento> elegibles(List<PoblacionElemento> todos, int desde, int hasta) {
		return todos.stream()
				.filter(e -> e.getPosicion() >= desde && e.getPosicion() <= hasta)
				.filter(e -> !e.isSeleccionado())
				.toList();
	}

	/** La muestra ya no corresponde a estos datos. La semilla se conserva: es un parámetro, no el resultado. */
	private void olvidarSorteo(Muestreo m) {
		m.setEjecutadoEn(null);
		muestreoElementoRepository.deleteByMuestreoId(m.getId());
		// La prueba también: se hizo con los parámetros de antes (B6).
		muestreoPruebaRepository.borrar(m.getId());
	}

	private MuestreoConfiguracionResponse responder(Muestreo m) {
		List<PoblacionElemento> todos = poblacionElementoRepository.findByMuestreoIdOrderByPosicion(m.getId());
		int desde = m.getRegistroDesde() == null ? 1 : m.getRegistroDesde();
		int hasta = m.getRegistroHasta() == null ? todos.size() : Math.min(m.getRegistroHasta(), todos.size());
		int sorteados = m.getEjecutadoEn() == null
				? 0
				: (int) muestreoElementoRepository.countByMuestreoIdAndTipo(m.getId(), TipoMuestreoElemento.ALEATORIO);
		return new MuestreoConfiguracionResponse(
				m.getId(),
				m.getFaseId(),
				m.getNombre(),
				m.getPoblacionNombre(),
				m.getTotalRegistrosPoblacion(),
				m.getTotalMontoPoblacion(),
				(int) todos.stream().filter(PoblacionElemento::isSeleccionado).count(),
				m.getFinalidadPrueba(),
				m.getCuentaExaminada(),
				m.getObjetivoPrueba(),
				m.getPoblacionProbada(),
				m.getUnidadMuestreo(),
				m.getProcedimiento(),
				m.getDefinicionError(),
				m.getJustificacion(),
				m.getTamanoMuestra(),
				m.getSemilla(),
				m.getRegistroDesde(),
				m.getRegistroHasta(),
				m.isPermitirDuplicados(),
				elegibles(todos, desde, hasta).size(),
				todos.stream().filter(PoblacionElemento::isSeleccionado).map(PoblacionElemento::getPosicion).toList(),
				m.getEjecutadoEn(),
				sorteados,
				m.getActualizadoEn());
	}

	/**
	 * La materialidad de ejecución de 4.1 (la de desempeño: redondeada si la hay, si no la calculada), o {@code null}.
	 * Es el único umbral de las observaciones, y se lee de 4.1 para que no haya dos números que digan lo mismo.
	 */
	private BigDecimal materialidadDeEjecucion(Long faseId) {
		Fase fase = faseRepository.findById(faseId).orElseThrow(() -> new FaseNoEncontradaException(faseId));
		return faseRepository.findByProyectoIdOrderByOrden(fase.getProyectoId()).stream()
				.filter(f -> CODIGO_MATERIALIDAD.equals(f.getCodigo()))
				.findFirst()
				.flatMap(f -> materialidadRepository.findByFaseId(f.getId()))
				.map(ma -> ma.getValorDesempenoRedondeado() != null ? ma.getValorDesempenoRedondeado() : ma.getValorDesempenoCalculado())
				.orElse(null);
	}

	private String simboloMoneda(Long faseId) {
		return faseRepository.findById(faseId)
				.flatMap(f -> proyectoRepository.findById(f.getProyectoId()))
				.map(p -> p.getMoneda() == Moneda.USD ? "US$" : "Bs")
				.orElse("");
	}

	private Muestreo obtener(Long muestreoId) {
		return muestreoRepository.findById(muestreoId).orElseThrow(() -> new MuestreoNoEncontradoException(muestreoId));
	}

	/** El tamaño se mira antes de leer los bytes; el formato, después, sobre el contenido real. */
	/**
	 * El archivo de población listo para el lector de Excel: un .xlsx/.xlsm tal cual, o un CSV convertido (2026-10-01).
	 * {@code original} y {@code mime} son lo que se guarda como evidencia: el archivo que subió la persona, no la
	 * conversión.
	 */
	private record ArchivoPoblacion(byte[] xlsx, byte[] original, String mime) {
	}

	/**
	 * Qué es el archivo, por su contenido y no por su nombre. Además del .xlsx y el CSV, se reconocen y se rechazan
	 * con qué hacer (2026-10-08) los que antes daban un error confuso: un .xlsx con contraseña (es un contenedor OLE2,
	 * y se tomaba por un .xls viejo), una planilla de LibreOffice (.ods, un ZIP que no es un libro de Excel), y las
	 * exportaciones de sistemas que se llaman .xls pero son una página HTML o un XML de Excel 2003, que entraban como
	 * un CSV de una sola columna.
	 */
	private ArchivoPoblacion leerPoblacion(MultipartFile archivo) {
		byte[] contenido = leerArchivo(archivo);
		if (empiezaCon(contenido, FIRMA_ZIP)) {
			if (contiene(contenido, "application/vnd.oasis.opendocument")) {
				throw new ArchivoInvalidoException(
						"El archivo es una planilla de LibreOffice (.ods). Ábrelo y guárdalo como Libro de Excel (.xlsx) antes de subirlo.");
			}
			return new ArchivoPoblacion(contenido, contenido, MIME_XLSX);
		}
		if (empiezaCon(contenido, FIRMA_OLE2)) {
			if (contiene(contenido, "EncryptedPackage")) {
				throw new ArchivoInvalidoException(
						"El archivo está protegido con contraseña. Quítale la contraseña en Excel (Archivo > Información > Proteger libro) y vuelve a subirlo.");
			}
			throw new ArchivoInvalidoException(
					"El archivo es un Excel 97-2003 (.xls). Ábrelo en Excel y guárdalo como .xlsx (Libro de Excel) antes de subirlo.");
		}
		String inicio = new String(contenido, 0, Math.min(contenido.length, 512), java.nio.charset.StandardCharsets.ISO_8859_1)
				.replace("\uFEFF", "").replace("ï»¿", "").stripLeading().toLowerCase(java.util.Locale.ROOT);
		if (inicio.startsWith("<!doctype") || inicio.startsWith("<html") || inicio.startsWith("<table")
				|| (inicio.startsWith("<?xml") && contiene(contenido, "office:spreadsheet"))) {
			throw new ArchivoInvalidoException(
					"El archivo no es un Excel de verdad: es una página web o un XML con nombre .xls, como los que exportan algunos "
							+ "sistemas. Ábrelo en Excel y guárdalo como Libro de Excel (.xlsx) antes de subirlo.");
		}
		if (CsvComoExcel.pareceTexto(contenido)) {
			return new ArchivoPoblacion(CsvComoExcel.convertir(contenido), contenido, "text/csv");
		}
		throw new ArchivoInvalidoException("El archivo no es un Excel (.xlsx o .xlsm) ni un CSV.");
	}

	private byte[] leerArchivo(MultipartFile archivo) {
		if (archivo == null || archivo.isEmpty()) {
			throw new ArchivoInvalidoException("El archivo está vacío");
		}
		if (archivo.getSize() > maxTamanoBytes) {
			throw new ArchivoInvalidoException("El archivo supera el tamaño máximo permitido (%d bytes)".formatted(maxTamanoBytes));
		}
		byte[] contenido;
		try {
			contenido = archivo.getBytes();
		} catch (IOException ex) {
			throw new ArchivoInvalidoException("No se pudo leer el archivo subido: " + ex.getMessage());
		}
		return contenido;
	}

	/** Si el contenido trae ese texto, en ASCII o en UTF-16 (los nombres de los flujos OLE2 van en UTF-16). */
	private static boolean contiene(byte[] contenido, String texto) {
		String latin = new String(contenido, java.nio.charset.StandardCharsets.ISO_8859_1);
		String utf16 = new String(texto.getBytes(java.nio.charset.StandardCharsets.UTF_16LE), java.nio.charset.StandardCharsets.ISO_8859_1);
		return latin.contains(texto) || latin.contains(utf16);
	}

	private static boolean empiezaCon(byte[] contenido, byte[] firma) {
		return contenido.length >= firma.length && Arrays.equals(contenido, 0, firma.length, firma, 0, firma.length);
	}
}
