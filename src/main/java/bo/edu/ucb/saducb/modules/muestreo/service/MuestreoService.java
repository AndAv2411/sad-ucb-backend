package bo.edu.ucb.saducb.modules.muestreo.service;

import bo.edu.ucb.saducb.common.exception.ArchivoInvalidoException;
import bo.edu.ucb.saducb.common.exception.MuestreoConfiguracionInvalidaException;
import bo.edu.ucb.saducb.common.exception.MuestreoNoEncontradoException;
import bo.edu.ucb.saducb.modules.evidencia.entity.ContextoEvidencia;
import bo.edu.ucb.saducb.modules.evidencia.service.EvidenciaService;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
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
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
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

	public PoblacionVistaPreviaResponse subirPoblacionVistaPrevia(MultipartFile archivo, Integer hoja) {
		validarArchivoXlsx(archivo);
		return poblacionExcelParser.previsualizar(leerBytes(archivo), hoja);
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
		validarArchivoXlsx(archivo);

		byte[] contenido = leerBytes(archivo);
		PoblacionExcelParser.ResultadoParseo resultado =
				poblacionExcelParser.parsearConMapeo(contenido, hoja, filaHeader, colNumeroFila, colCodigo, colCliente, colSaldo);
		List<FilaPoblacionDto> filas = resultado.filas();
		if (filas.isEmpty()) {
			throw new ArchivoInvalidoException("El archivo no contiene filas de datos válidas");
		}

		evidenciaService.subir(
				contenido, archivo.getOriginalFilename(), archivo.getContentType(), faseId,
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
		muestreo.setIntervaloMuestreoCalculado(null);
		muestreo.setTamanoMuestra(null);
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

	@Transactional
	public void actualizarPartidasEspecificas(Long faseId, PartidasEspecificasRequest request) {
		faseService.validarNoAprobada(faseId);
		Muestreo muestreo = muestreoRepository.findByFaseId(faseId).orElseThrow(() -> new MuestreoNoEncontradoException(faseId));

		Set<Long> idsSolicitados = new HashSet<>(request.poblacionElementoIds());
		List<PoblacionElemento> todos = poblacionElementoRepository.findByMuestreoIdOrderByNumeroFila(muestreo.getId());
		todos.forEach(elemento -> elemento.setSeleccionado(idsSolicitados.contains(elemento.getId())));
		poblacionElementoRepository.saveAll(todos);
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
		muestreo.setValorMonetarioPoblacion(request.valorMonetarioPoblacion());
		muestreo.setMaterialidadEjecucion(request.materialidadEjecucion());
		muestreo.setFactorConfianza(request.factorConfianza());
		muestreo.setJustificacionFactorConfianza(request.justificacionFactorConfianza());
		muestreo.setDesviacionesEsperadas(request.desviacionesEsperadas());
		muestreo.setRiesgoIncorreccionMaterial(request.riesgoIncorreccionMaterial());
		muestreo.setReduccionRiesgoPruebasControles(request.reduccionRiesgoPruebasControles());
		muestreo.setReduccionRiesgoOtrosProcedimientos(request.reduccionRiesgoOtrosProcedimientos());
		// Cambiar la configuración invalida cualquier muestra ya calculada, igual que un re-upload de población.
		muestreo.setIntervaloMuestreoCalculado(null);
		muestreo.setTamanoMuestra(null);
		muestreo = muestreoRepository.saveAndFlush(muestreo);
		// Releer: Postgres redondea actualizado_en a microsegundos, y la versión devuelta tiene que ser la que el
		// próximo PUT va a comparar (mismo motivo que en EntornoExternoService).
		entityManager.refresh(muestreo);
		muestreoElementoRepository.deleteByMuestreoId(muestreo.getId());

		return mapearConfiguracion(muestreo);
	}

	@Transactional
	public List<MuestreoElementoResponse> ejecutar(Long faseId) {
		faseService.validarNoAprobada(faseId);
		Muestreo muestreo = muestreoRepository.findByFaseId(faseId).orElseThrow(() -> new MuestreoNoEncontradoException(faseId));

		if (muestreo.getMaterialidadEjecucion() == null) {
			throw new MuestreoConfiguracionInvalidaException("Falta definir la materialidad de ejecución antes de ejecutar el muestreo.");
		}
		if (muestreo.getFactorConfianza() == null || muestreo.getFactorConfianza().isBlank()) {
			throw new MuestreoConfiguracionInvalidaException("Falta definir el factor de confianza antes de ejecutar el muestreo.");
		}
		if (muestreo.getValorMonetarioPoblacion() == null) {
			throw new MuestreoConfiguracionInvalidaException(
					"Falta definir el valor monetario de la población antes de ejecutar el muestreo.");
		}
		// Acepta "3,0" y "2,31 (90 %)", y rechaza el porcentaje (95) en vez del factor: ver FactorConfianza.
		BigDecimal factorConfianza = FactorConfianza.interpretar(muestreo.getFactorConfianza());
		if (poblacionElementoRepository.countByMuestreoId(muestreo.getId()) == 0) {
			throw new MuestreoConfiguracionInvalidaException("No se cargó ninguna población para esta fase.");
		}

		BigDecimal intervalo = muestreo.getMaterialidadEjecucion().divide(factorConfianza, 2, RoundingMode.HALF_UP);
		if (intervalo.compareTo(BigDecimal.ZERO) <= 0) {
			throw new MuestreoConfiguracionInvalidaException("El intervalo de muestreo calculado debe ser mayor a cero.");
		}

		List<PoblacionElemento> todos = poblacionElementoRepository.findByMuestreoIdOrderByNumeroFila(muestreo.getId());
		List<PoblacionElemento> partidasEspecificas = todos.stream()
				.filter(PoblacionElemento::isSeleccionado)
				.filter(this::tieneSaldoPositivo)
				.toList();
		List<PoblacionElemento> resto =
				todos.stream().filter(e -> !e.isSeleccionado()).filter(this::tieneSaldoPositivo).toList();

		BigDecimal sumaPartidasEspecificas =
				partidasEspecificas.stream().map(PoblacionElemento::getSaldo).reduce(BigDecimal.ZERO, BigDecimal::add);

		BigDecimal numerador = muestreo.getValorMonetarioPoblacion().subtract(sumaPartidasEspecificas);
		int tamanoMuestra;
		if (numerador.compareTo(BigDecimal.ZERO) <= 0) {
			tamanoMuestra = 0;
		} else {
			tamanoMuestra = numerador.divide(intervalo, MathContext.DECIMAL64).setScale(0, RoundingMode.CEILING).intValueExact();
		}

		Set<Long> seleccionados = seleccionarSistematico(resto, intervalo, tamanoMuestra);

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

		muestreo.setIntervaloMuestreoCalculado(intervalo);
		muestreo.setTamanoMuestra(tamanoMuestra);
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
	 * Selección sistemática por intervalo monetario (MUM): arranque aleatorio en [0, intervalo), cada posición
	 * objetivo sucesiva cae "intervalo" $ más adelante sobre el acumulado de la población. Un elemento con saldo
	 * mayor al intervalo puede cubrir varias posiciones — se deduplica por elemento (comportamiento correcto).
	 */
	private Set<Long> seleccionarSistematico(List<PoblacionElemento> resto, BigDecimal intervalo, int tamanoMuestra) {
		Set<Long> seleccionados = new LinkedHashSet<>();
		if (tamanoMuestra <= 0 || resto.isEmpty()) {
			return seleccionados;
		}
		BigDecimal arranque = BigDecimal.valueOf(ThreadLocalRandom.current().nextDouble())
				.multiply(intervalo)
				.setScale(2, RoundingMode.HALF_UP);
		BigDecimal acumulado = BigDecimal.ZERO;
		for (PoblacionElemento elemento : resto) {
			BigDecimal inicioRango = acumulado;
			BigDecimal finRango = acumulado.add(elemento.getSaldo());
			for (int k = 0; k < tamanoMuestra; k++) {
				BigDecimal objetivo = arranque.add(intervalo.multiply(BigDecimal.valueOf(k)));
				if (objetivo.compareTo(inicioRango) >= 0 && objetivo.compareTo(finRango) < 0) {
					seleccionados.add(elemento.getId());
				}
			}
			acumulado = finRango;
		}
		return seleccionados;
	}

	private boolean tieneSaldoPositivo(PoblacionElemento elemento) {
		return elemento.getSaldo() != null && elemento.getSaldo().compareTo(BigDecimal.ZERO) > 0;
	}

	private MuestreoConfiguracionResponse mapearConfiguracion(Muestreo m) {
		return new MuestreoConfiguracionResponse(
				m.getPoblacionNombre(),
				m.getTotalRegistrosPoblacion(),
				m.getTotalMontoPoblacion(),
				m.getValorMonetarioPoblacion(),
				m.getMaterialidadEjecucion(),
				m.getFactorConfianza(),
				m.getJustificacionFactorConfianza(),
				m.getDesviacionesEsperadas(),
				m.getRiesgoIncorreccionMaterial(),
				m.getReduccionRiesgoPruebasControles(),
				m.getReduccionRiesgoOtrosProcedimientos(),
				m.getIntervaloMuestreoCalculado(),
				m.getTamanoMuestra(),
				m.getActualizadoEn());
	}

	private void validarArchivoXlsx(MultipartFile archivo) {
		if (archivo == null || archivo.isEmpty()) {
			throw new ArchivoInvalidoException("El archivo está vacío");
		}
		if (archivo.getSize() > maxTamanoBytes) {
			throw new ArchivoInvalidoException("El archivo supera el tamaño máximo permitido (%d bytes)".formatted(maxTamanoBytes));
		}
		if (!MIME_XLSX.equals(archivo.getContentType())) {
			throw new ArchivoInvalidoException("Solo se aceptan archivos .xlsx: " + archivo.getContentType());
		}
	}

	private byte[] leerBytes(MultipartFile archivo) {
		try {
			return archivo.getBytes();
		} catch (IOException ex) {
			throw new ArchivoInvalidoException("No se pudo leer el archivo subido: " + ex.getMessage());
		}
	}
}
