package bo.edu.ucb.saducb.modules.muestreo.service;

import bo.edu.ucb.saducb.common.exception.ArchivoInvalidoException;
import bo.edu.ucb.saducb.common.exception.MuestreoConfiguracionInvalidaException;
import bo.edu.ucb.saducb.common.exception.MuestreoNoEncontradoException;
import bo.edu.ucb.saducb.modules.evidencia.entity.ContextoEvidencia;
import bo.edu.ucb.saducb.modules.evidencia.service.EvidenciaService;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.modules.muestreo.dto.CalculoMuestreoDto;
import bo.edu.ucb.saducb.modules.muestreo.dto.CandidatoRevisionDto;
import bo.edu.ucb.saducb.modules.muestreo.dto.RevisionPoblacionDto;
import bo.edu.ucb.saducb.modules.muestreo.dto.EjecucionMuestreoDto;
import bo.edu.ucb.saducb.modules.muestreo.dto.FilaPoblacionDto;
import bo.edu.ucb.saducb.modules.muestreo.dto.MuestreoConfiguracionRequest;
import bo.edu.ucb.saducb.modules.muestreo.dto.MuestreoConfiguracionResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.MuestreoElementoResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.PartidasEspecificasRequest;
import bo.edu.ucb.saducb.modules.muestreo.dto.PoblacionElementoResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.PoblacionPaginadaResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.PoblacionResumenResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.PoblacionVistaPreviaResponse;
import bo.edu.ucb.saducb.modules.muestreo.entity.Muestreo;
import bo.edu.ucb.saducb.modules.muestreo.entity.MuestreoElemento;
import bo.edu.ucb.saducb.modules.muestreo.entity.PoblacionElemento;
import bo.edu.ucb.saducb.modules.muestreo.entity.TipoMuestreoElemento;
import bo.edu.ucb.saducb.modules.muestreo.repository.MuestreoElementoRepository;
import bo.edu.ucb.saducb.modules.muestreo.repository.MuestreoRepository;
import bo.edu.ucb.saducb.modules.muestreo.repository.PoblacionElementoRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class MuestreoService {

	private static final String MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

	/**
	 * Los primeros bytes de un archivo OOXML —un .xlsx o un .xlsm son un ZIP por dentro—. Desde el 2026-09-24 el
	 * formato se decide por <b>esto y no por el tipo MIME que manda el navegador</b>.
	 *
	 * <p>El motivo: en Windows el navegador saca el MIME del registro, así que el mismo .xlsx llega como
	 * {@code application/vnd.openxmlformats-...} en una máquina con Excel instalado y como
	 * {@code application/octet-stream} en una sin él. Comprobado con la planilla real de la cátedra: los mismos
	 * bytes, 200 con un MIME y 400 con el otro. Se rechazaba un archivo correcto diciéndole al usuario "solo se
	 * aceptan archivos .xlsx" sobre el .xlsx que acababa de subir. La firma no depende de la máquina de nadie.
	 */
	private static final byte[] FIRMA_ZIP = {0x50, 0x4B, 0x03, 0x04};

	/** La de un documento OLE2: un Excel 97-2003 (.xls), que esta vía no lee. Sirve para decirlo con precisión. */
	private static final byte[] FIRMA_OLE2 = {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0};

	private final MuestreoRepository muestreoRepository;
	private final PoblacionElementoRepository poblacionElementoRepository;
	private final MuestreoElementoRepository muestreoElementoRepository;
	private final FaseService faseService;
	private final EvidenciaService evidenciaService;
	private final PoblacionExcelParser poblacionExcelParser;
	private final long maxTamanoBytes;

	@PersistenceContext
	private EntityManager entityManager;

	public MuestreoService(
			MuestreoRepository muestreoRepository,
			PoblacionElementoRepository poblacionElementoRepository,
			MuestreoElementoRepository muestreoElementoRepository,
			FaseService faseService,
			EvidenciaService evidenciaService,
			PoblacionExcelParser poblacionExcelParser,
			@Value("${sad-ucb.storage.max-tamano-bytes}") long maxTamanoBytes) {
		this.muestreoRepository = muestreoRepository;
		this.poblacionElementoRepository = poblacionElementoRepository;
		this.muestreoElementoRepository = muestreoElementoRepository;
		this.faseService = faseService;
		this.evidenciaService = evidenciaService;
		this.poblacionExcelParser = poblacionExcelParser;
		this.maxTamanoBytes = maxTamanoBytes;
	}

	public PoblacionVistaPreviaResponse subirPoblacionVistaPrevia(MultipartFile archivo, Integer hoja, Integer desdeFila) {
		return poblacionExcelParser.previsualizar(validarYLeerXlsx(archivo), hoja, desdeFila);
	}

	@Transactional
	public PoblacionResumenResponse subirPoblacion(
			Long faseId,
			MultipartFile archivo,
			String nombrePoblacion,
			Integer hoja,
			int filaHeader,
			Integer colNumeroFila,
			Integer colCodigo,
			Integer colCliente,
			int colSaldo,
			Long usuarioId) {
		faseService.validarNoAprobada(faseId);
		byte[] contenido = validarYLeerXlsx(archivo);
		PoblacionExcelParser.ResultadoParseo resultado =
				poblacionExcelParser.parsearConMapeo(contenido, hoja, filaHeader, colNumeroFila, colCodigo, colCliente, colSaldo);
		List<FilaPoblacionDto> filas = resultado.filas();
		if (filas.isEmpty()) {
			throw new ArchivoInvalidoException("El archivo no contiene filas de datos válidas");
		}

		// El MIME que se guarda es el canónico, no el que dijo el navegador: el contenido ya está verificado, y
		// EvidenciaService no acepta octet-stream —con el del navegador, la importación fallaba después de haber
		// parseado el archivo entero bien—.
		evidenciaService.subir(
				contenido, archivo.getOriginalFilename(), MIME_XLSX, faseId,
				ContextoEvidencia.POBLACION_MUESTREO, null, usuarioId);

		Muestreo muestreo = muestreoRepository.findByFaseId(faseId).orElseGet(() -> {
			Muestreo nuevo = new Muestreo();
			nuevo.setFaseId(faseId);
			return nuevo;
		});
		String nombre = (nombrePoblacion == null || nombrePoblacion.isBlank()) ? archivo.getOriginalFilename() : nombrePoblacion;
		BigDecimal totalMonto = filas.stream().map(FilaPoblacionDto::saldo).reduce(BigDecimal.ZERO, BigDecimal::add);
		muestreo.setPoblacionNombre(nombre);
		muestreo.setTotalRegistrosPoblacion(filas.size());
		muestreo.setTotalMontoPoblacion(totalMonto);
		olvidarEjecucion(muestreo);
		muestreo = muestreoRepository.save(muestreo);
		Long muestreoId = muestreo.getId();

		poblacionElementoRepository.deleteByMuestreoId(muestreoId);
		muestreoElementoRepository.deleteByMuestreoId(muestreoId);
		poblacionElementoRepository.saveAll(filas.stream()
				.map(f -> new PoblacionElemento(muestreoId, f.numeroFila(), f.codigo(), f.cliente(), f.saldo()))
				.toList());

		// Negativos y ceros se importan y suman, pero no entran a la muestra —ni al sorteo ni como partida específica,
		// ver ejecutar—: se avisa para que el auditor los revise aparte.
		int negativos = (int) filas.stream().filter(f -> f.saldo().signum() < 0).count();
		int enCero = (int) filas.stream().filter(f -> f.saldo().signum() == 0).count();
		return new PoblacionResumenResponse(
				muestreo.getPoblacionNombre(),
				muestreo.getTotalRegistrosPoblacion(),
				muestreo.getTotalMontoPoblacion(),
				resultado.omitidasSinSaldo(),
				resultado.filasNoDatos(),
				negativos,
				enCero);
	}

	@Transactional(readOnly = true)
	public PoblacionPaginadaResponse obtenerPoblacion(Long faseId, Pageable pageable) {
		return muestreoRepository
				.findByFaseId(faseId)
				.map(muestreo -> {
					Page<PoblacionElemento> pagina = poblacionElementoRepository.findByMuestreoIdOrderByNumeroFila(muestreo.getId(), pageable);
					return new PoblacionPaginadaResponse(
							pagina.getContent().stream().map(PoblacionElementoResponse::desde).toList(),
							pagina.getNumber(),
							pagina.getTotalPages(),
							pagina.getTotalElements(),
							muestreo.getPoblacionNombre(),
							muestreo.getTotalRegistrosPoblacion(),
							muestreo.getTotalMontoPoblacion());
				})
				.orElseGet(() -> new PoblacionPaginadaResponse(List.of(), 0, 0, 0, null, null, null));
	}

	/**
	 * Marcar partidas específicas cambia la población que se muestrea —esas filas salen del sorteo y se examinan al
	 * 100 %—, así que invalida la muestra ya ejecutada, igual que cambiar el cuestionario.
	 */
	@Transactional
	public void actualizarPartidasEspecificas(Long faseId, PartidasEspecificasRequest request) {
		faseService.validarNoAprobada(faseId);
		Muestreo muestreo = muestreoRepository.findByFaseId(faseId).orElseThrow(() -> new MuestreoNoEncontradoException(faseId));

		Set<Long> idsSolicitados = new HashSet<>(request.poblacionElementoIds());
		List<PoblacionElemento> todos = poblacionElementoRepository.findByMuestreoIdOrderByNumeroFila(muestreo.getId());
		todos.forEach(elemento -> elemento.setSeleccionado(idsSolicitados.contains(elemento.getId())));
		poblacionElementoRepository.saveAll(todos);

		olvidarEjecucion(muestreo);
		muestreoRepository.save(muestreo);
		muestreoElementoRepository.deleteByMuestreoId(muestreo.getId());
	}

	/**
	 * La revisión aritmética de la población (2026-09-24): qué conviene mirar antes de sortear.
	 *
	 * <p>Ocupa el lugar que el diseño original le daba a la IA en esta sub-fase. Son seis reglas y ninguna
	 * inventa un umbral — ver {@link RevisionAritmeticaPoblacion}. <b>Se calcula al vuelo</b>: si cambia la
	 * materialidad, los candidatos cambian solos. Guardarlos repetiría el problema de los derivados
	 * desincronizados que ya costó la V27.
	 *
	 * <p>El intervalo sale del cálculo del cuestionario, que puede no existir todavía; en ese caso las dos
	 * reglas con umbral no se aplican y el resto sí. Sin población importada devuelve una revisión vacía, no
	 * un error: la sub-fase se puede abrir antes de cargar nada.
	 */
	@Transactional(readOnly = true)
	public RevisionPoblacionDto revisarPoblacion(Long faseId) {
		var muestreo = muestreoRepository.findByFaseId(faseId);
		if (muestreo.isEmpty()) {
			return new RevisionPoblacionDto(null, null, 0, 0, List.of());
		}
		Muestreo m = muestreo.get();
		List<PoblacionElemento> elementos = poblacionElementoRepository.findByMuestreoIdOrderByNumeroFila(m.getId());

		BigDecimal intervalo = null;
		if (m.getMaterialidadEjecucion() != null && m.getRiesgoIncorreccionMaterial() != null) {
			intervalo = ModeloMuestreoMum.calcular(
							poblacionElementoRepository.sumarSaldosPositivos(m.getId(), false),
							m.getMaterialidadEjecucion(),
							m.getIncorreccionEsperada(),
							m.getRiesgoIncorreccionMaterial(),
							m.isOtrosProcedimientosSustantivos())
					.intervalo();
		}

		List<CandidatoRevisionDto> candidatos =
				RevisionAritmeticaPoblacion.revisar(elementos, intervalo, m.getMaterialidadEjecucion());
		return new RevisionPoblacionDto(
				intervalo,
				m.getMaterialidadEjecucion(),
				elementos.size(),
				RevisionAritmeticaPoblacion.contarImportesSinCentavos(elementos),
				candidatos);
	}

	@Transactional(readOnly = true)
	public MuestreoConfiguracionResponse obtenerConfiguracion(Long faseId) {
		return muestreoRepository.findByFaseId(faseId).map(this::mapearConfiguracion).orElseGet(MuestreoConfiguracionResponse::vacio);
	}

	@Transactional
	public MuestreoConfiguracionResponse actualizarConfiguracion(Long faseId, MuestreoConfiguracionRequest request) {
		faseService.validarNoAprobada(faseId);
		Muestreo muestreo = muestreoRepository.findByFaseId(faseId).orElseGet(() -> {
			Muestreo nuevo = new Muestreo();
			nuevo.setFaseId(faseId);
			return nuevo;
		});
		if (request.version() != null && !Objects.equals(request.version(), muestreo.getActualizadoEn())) {
			throw new OptimisticLockingFailureException(
					"La versión enviada para la configuración de muestreo de la fase " + faseId + " no coincide con la actual.");
		}
		// Un cuestionario que no deja margen bajo la materialidad se rechaza al guardarlo, no al ejecutarlo: el
		// auditor se entera mientras todavía está mirando los campos que lo causan.
		boolean otrosProcedimientos = Boolean.TRUE.equals(request.otrosProcedimientosSustantivos());
		if (request.materialidadEjecucion() != null && request.riesgoIncorreccionMaterial() != null) {
			ModeloMuestreoMum.calcular(
					BigDecimal.ZERO,
					request.materialidadEjecucion(),
					request.incorreccionEsperada(),
					request.riesgoIncorreccionMaterial(),
					otrosProcedimientos);
		}
		muestreo.setMaterialidadEjecucion(request.materialidadEjecucion());
		muestreo.setIncorreccionEsperada(request.incorreccionEsperada());
		muestreo.setRiesgoIncorreccionMaterial(request.riesgoIncorreccionMaterial());
		muestreo.setOtrosProcedimientosSustantivos(otrosProcedimientos);
		// La ficha de la prueba: describe qué prueba es, no entra en ningún cálculo.
		muestreo.setFinalidadPrueba(request.finalidadPrueba());
		muestreo.setCuentaExaminada(request.cuentaExaminada());
		muestreo.setObjetivoPrueba(request.objetivoPrueba());
		muestreo.setPoblacionProbada(request.poblacionProbada());
		muestreo.setUnidadMuestreo(request.unidadMuestreo());
		muestreo.setProcedimiento(request.procedimiento());
		muestreo.setDefinicionError(request.definicionError());
		muestreo.setJustificacion(request.justificacion());
		// Cambiar la configuración invalida cualquier muestra ya calculada, igual que un re-upload de población.
		olvidarEjecucion(muestreo);
		muestreo = muestreoRepository.saveAndFlush(muestreo);
		// Releer: Postgres redondea actualizado_en a microsegundos, y la versión devuelta tiene que ser la que el
		// próximo PUT va a comparar (mismo motivo que en EntornoExternoService).
		entityManager.refresh(muestreo);
		muestreoElementoRepository.deleteByMuestreoId(muestreo.getId());

		return mapearConfiguracion(muestreo);
	}

	/**
	 * Calcula el tamaño de la muestra con el modelo de la NIA 530 y corre la selección sistemática sobre la población
	 * sujeta a muestreo. Ver {@link ModeloMuestreoMum} para las fórmulas y de dónde sale cada factor.
	 */
	@Transactional
	public List<MuestreoElementoResponse> ejecutar(Long faseId) {
		faseService.validarNoAprobada(faseId);
		Muestreo muestreo = muestreoRepository.findByFaseId(faseId).orElseThrow(() -> new MuestreoNoEncontradoException(faseId));

		if (muestreo.getMaterialidadEjecucion() == null) {
			throw new MuestreoConfiguracionInvalidaException("Falta definir la materialidad de ejecución antes de ejecutar el muestreo.");
		}
		if (muestreo.getRiesgoIncorreccionMaterial() == null) {
			throw new MuestreoConfiguracionInvalidaException(
					"Falta valorar el riesgo de incorrección material antes de ejecutar el muestreo: de ahí sale el factor de confiabilidad.");
		}
		if (poblacionElementoRepository.countByMuestreoId(muestreo.getId()) == 0) {
			throw new MuestreoConfiguracionInvalidaException("No se cargó ninguna población para esta fase.");
		}

		List<PoblacionElemento> todos = poblacionElementoRepository.findByMuestreoIdOrderByNumeroFila(muestreo.getId());
		List<PoblacionElemento> partidasEspecificas = todos.stream()
				.filter(PoblacionElemento::isSeleccionado)
				.filter(this::tieneSaldoPositivo)
				.toList();
		List<PoblacionElemento> resto =
				todos.stream().filter(e -> !e.isSeleccionado()).filter(this::tieneSaldoPositivo).toList();

		BigDecimal valorSujetoAMuestreo =
				resto.stream().map(PoblacionElemento::getSaldo).reduce(BigDecimal.ZERO, BigDecimal::add);

		ModeloMuestreoMum.Calculo calculo = ModeloMuestreoMum.calcular(
				valorSujetoAMuestreo,
				muestreo.getMaterialidadEjecucion(),
				muestreo.getIncorreccionEsperada(),
				muestreo.getRiesgoIncorreccionMaterial(),
				muestreo.isOtrosProcedimientosSustantivos());

		BigDecimal arranque = BigDecimal.valueOf(ThreadLocalRandom.current().nextDouble())
				.multiply(calculo.intervalo())
				.setScale(2, RoundingMode.HALF_UP);
		Set<Long> seleccionados = seleccionarSistematico(resto, calculo.intervalo(), arranque);

		muestreoElementoRepository.deleteByMuestreoId(muestreo.getId());
		List<MuestreoElemento> nuevosElementos = new ArrayList<>();
		for (PoblacionElemento pe : partidasEspecificas) {
			nuevosElementos.add(
					new MuestreoElemento(muestreo.getId(), TipoMuestreoElemento.PARTIDA_ESPECIFICA, pe.getNumeroFila(), pe.getCliente(), pe.getSaldo()));
		}
		Map<Long, PoblacionElemento> restoPorId = resto.stream().collect(Collectors.toMap(PoblacionElemento::getId, e -> e));
		for (Long id : seleccionados) {
			PoblacionElemento pe = restoPorId.get(id);
			nuevosElementos.add(new MuestreoElemento(muestreo.getId(), TipoMuestreoElemento.ALEATORIO, pe.getNumeroFila(), pe.getCliente(), pe.getSaldo()));
		}
		muestreoElementoRepository.saveAll(nuevosElementos);

		muestreo.setArranqueAleatorio(arranque);
		muestreoRepository.save(muestreo);

		return obtenerResultado(faseId);
	}

	@Transactional(readOnly = true)
	public List<MuestreoElementoResponse> obtenerResultado(Long faseId) {
		Muestreo muestreo = muestreoRepository.findByFaseId(faseId).orElseThrow(() -> new MuestreoNoEncontradoException(faseId));
		return muestreoElementoRepository.findByMuestreoIdOrderByTipoDescNumeroRegistro(muestreo.getId()).stream()
				.map(MuestreoElementoResponse::desde)
				.toList();
	}

	@Transactional
	public List<MuestreoElementoResponse> confirmar(Long faseId) {
		faseService.validarNoAprobada(faseId);
		Muestreo muestreo = muestreoRepository.findByFaseId(faseId).orElseThrow(() -> new MuestreoNoEncontradoException(faseId));
		if (muestreoElementoRepository.findByMuestreoIdOrderByTipoDescNumeroRegistro(muestreo.getId()).isEmpty()) {
			throw new MuestreoConfiguracionInvalidaException("Ejecuta el muestreo antes de confirmarlo.");
		}
		return obtenerResultado(faseId);
	}

	/**
	 * Selección sistemática por intervalo monetario (MUM): se recorre la población acumulando saldos y se toma el
	 * elemento donde cae cada unidad monetaria objetivo —el arranque aleatorio, y de ahí una cada "intervalo" pesos—.
	 * Así cada boliviano de la población tiene la misma probabilidad de salir, que es de donde el MUM saca su
	 * representatividad.
	 *
	 * <p>Un elemento con saldo mayor al intervalo cubre varias posiciones seguidas: entra una sola vez, porque una
	 * sola vez se examina. Y no puede no salir. Ese es el rasgo que la NIA 530 busca en el MUM, no un sesgo: cuanto
	 * más grande el saldo, más probable es que se revise.
	 *
	 * <p>El recorrido es una sola pasada sobre la población en orden de número de fila. Con el arranque guardado, la
	 * misma población da exactamente la misma muestra.
	 */
	private Set<Long> seleccionarSistematico(List<PoblacionElemento> resto, BigDecimal intervalo, BigDecimal arranque) {
		Set<Long> seleccionados = new LinkedHashSet<>();
		BigDecimal objetivo = arranque;
		BigDecimal acumulado = BigDecimal.ZERO;
		for (PoblacionElemento elemento : resto) {
			BigDecimal finRango = acumulado.add(elemento.getSaldo());
			boolean alcanzado = false;
			while (objetivo.compareTo(finRango) < 0) {
				alcanzado = true;
				objetivo = objetivo.add(intervalo);
			}
			if (alcanzado) {
				seleccionados.add(elemento.getId());
			}
			acumulado = finRango;
		}
		return seleccionados;
	}

	/**
	 * La corrida deja de existir: esa muestra ya no corresponde a estos datos. Con el arranque se va todo, porque el
	 * arranque es lo único que se guardaba de ella.
	 */
	private void olvidarEjecucion(Muestreo muestreo) {
		muestreo.setArranqueAleatorio(null);
	}

	private boolean tieneSaldoPositivo(PoblacionElemento elemento) {
		return elemento.getSaldo() != null && elemento.getSaldo().compareTo(BigDecimal.ZERO) > 0;
	}

	private MuestreoConfiguracionResponse mapearConfiguracion(Muestreo m) {
		BigDecimal valorPartidasEspecificas = poblacionElementoRepository.sumarSaldosPositivos(m.getId(), true);
		BigDecimal valorSujetoAMuestreo = poblacionElementoRepository.sumarSaldosPositivos(m.getId(), false);

		CalculoMuestreoDto calculo = null;
		if (m.getMaterialidadEjecucion() != null && m.getRiesgoIncorreccionMaterial() != null) {
			calculo = CalculoMuestreoDto.desde(ModeloMuestreoMum.calcular(
					valorSujetoAMuestreo,
					m.getMaterialidadEjecucion(),
					m.getIncorreccionEsperada(),
					m.getRiesgoIncorreccionMaterial(),
					m.isOtrosProcedimientosSustantivos()));
		}
		// El arranque aleatorio es la marca de que hubo corrida. Se cuentan solo las filas sorteadas: las partidas
		// específicas están en la muestra porque alguien las eligió a mano, no porque salieran.
		EjecucionMuestreoDto ejecucion = null;
		if (m.getArranqueAleatorio() != null) {
			int seleccionadasPorSorteo = (int) muestreoElementoRepository
					.findByMuestreoIdOrderByTipoDescNumeroRegistro(m.getId()).stream()
					.filter(e -> e.getTipo() == TipoMuestreoElemento.ALEATORIO)
					.count();
			ejecucion = new EjecucionMuestreoDto(m.getArranqueAleatorio(), seleccionadasPorSorteo);
		}

		return new MuestreoConfiguracionResponse(
				m.getPoblacionNombre(),
				m.getTotalRegistrosPoblacion(),
				m.getTotalMontoPoblacion(),
				valorPartidasEspecificas,
				valorSujetoAMuestreo,
				m.getMaterialidadEjecucion(),
				m.getIncorreccionEsperada(),
				m.getRiesgoIncorreccionMaterial(),
				m.isOtrosProcedimientosSustantivos(),
				m.getFinalidadPrueba(),
				m.getCuentaExaminada(),
				m.getObjetivoPrueba(),
				m.getPoblacionProbada(),
				m.getUnidadMuestreo(),
				m.getProcedimiento(),
				m.getDefinicionError(),
				m.getJustificacion(),
				calculo,
				ejecucion,
				m.getActualizadoEn());
	}

	/**
	 * Valida y devuelve el contenido. El tamaño se mira <b>antes</b> de leer los bytes, que es lo que tiene sentido
	 * comprobar sin cargar el archivo entero en memoria; el formato, después, sobre el contenido real.
	 */
	private byte[] validarYLeerXlsx(MultipartFile archivo) {
		if (archivo == null || archivo.isEmpty()) {
			throw new ArchivoInvalidoException("El archivo está vacío");
		}
		if (archivo.getSize() > maxTamanoBytes) {
			throw new ArchivoInvalidoException("El archivo supera el tamaño máximo permitido (%d bytes)".formatted(maxTamanoBytes));
		}
		byte[] contenido = leerBytes(archivo);
		if (!empiezaCon(contenido, FIRMA_ZIP)) {
			throw new ArchivoInvalidoException(motivoFormato(contenido));
		}
		return contenido;
	}

	/** Qué decirle al usuario cuando el archivo no es OOXML, nombrando el formato que sí parece ser. */
	private static String motivoFormato(byte[] contenido) {
		if (empiezaCon(contenido, FIRMA_OLE2)) {
			return "El archivo es un Excel 97-2003 (.xls). Ábrelo en Excel y guárdalo como .xlsx (Libro de Excel) "
					+ "antes de subirlo.";
		}
		return "El archivo no es un Excel .xlsx ni .xlsm. Si es un .csv o un .txt, ábrelo en Excel y guárdalo como "
				+ ".xlsx antes de subirlo.";
	}

	private static boolean empiezaCon(byte[] contenido, byte[] firma) {
		if (contenido.length < firma.length) {
			return false;
		}
		return Arrays.equals(contenido, 0, firma.length, firma, 0, firma.length);
	}

	private byte[] leerBytes(MultipartFile archivo) {
		try {
			return archivo.getBytes();
		} catch (IOException ex) {
			throw new ArchivoInvalidoException("No se pudo leer el archivo subido: " + ex.getMessage());
		}
	}
}
