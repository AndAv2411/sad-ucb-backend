package bo.edu.ucb.saducb.modules.evidencia.service;

import bo.edu.ucb.saducb.modules.actividad.entity.TipoActividad;
import bo.edu.ucb.saducb.modules.actividad.service.ActividadProyectoService;
import bo.edu.ucb.saducb.modules.ciclo.entity.CicloAuditoria;
import org.springframework.dao.DataIntegrityViolationException;
import java.util.EnumSet;
import bo.edu.ucb.saducb.modules.notificacion.service.NotificacionService;
import bo.edu.ucb.saducb.common.exception.VersionEvidenciaException;
import bo.edu.ucb.saducb.common.audit.Auditable;
import bo.edu.ucb.saducb.common.exception.ArchivoInvalidoException;
import bo.edu.ucb.saducb.common.exception.CicloAuditoriaNoEncontradoException;
import bo.edu.ucb.saducb.common.exception.DescripcionDemasiadoLargaException;
import bo.edu.ucb.saducb.common.exception.EvidenciaNoEncontradaException;
import bo.edu.ucb.saducb.common.exception.FaseNoEncontradaException;
import bo.edu.ucb.saducb.common.exception.MpaBloqueadoException;
import bo.edu.ucb.saducb.modules.ciclo.repository.CicloAuditoriaRepository;
import bo.edu.ucb.saducb.modules.evidencia.dto.EvidenciaResponse;
import bo.edu.ucb.saducb.modules.evidencia.entity.ContextoEvidencia;
import bo.edu.ucb.saducb.modules.evidencia.entity.Evidencia;
import bo.edu.ucb.saducb.modules.evidencia.repository.EvidenciaRepository;
import bo.edu.ucb.saducb.modules.fase.entity.EstadoFase;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.shared.storage.StorageService;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import bo.edu.ucb.saducb.shared.storage.NombreArchivoSeguro;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class EvidenciaService {

	/** Largo de {@code evidencia.descripcion} (V24). */
	static final int MAX_DESCRIPCION = 500;

	private final EvidenciaRepository evidenciaRepository;
	private final FaseRepository faseRepository;
	private final FaseService faseService;
	private final StorageService storageService;
	private final CicloAuditoriaRepository cicloAuditoriaRepository;
	private final NotificacionService notificacionService;
	private final ActividadProyectoService actividadService;
	private final long maxTamanoBytes;
	private final Set<String> tiposMimePermitidos;

	public EvidenciaService(
			EvidenciaRepository evidenciaRepository,
			FaseRepository faseRepository,
			FaseService faseService,
			StorageService storageService,
			CicloAuditoriaRepository cicloAuditoriaRepository,
			NotificacionService notificacionService,
			ActividadProyectoService actividadService,
			@Value("${sad-ucb.storage.max-tamano-bytes}") long maxTamanoBytes,
			@Value("${sad-ucb.storage.tipos-mime-permitidos}") String tiposMimePermitidosCsv) {
		this.evidenciaRepository = evidenciaRepository;
		this.faseRepository = faseRepository;
		this.faseService = faseService;
		this.storageService = storageService;
		this.cicloAuditoriaRepository = cicloAuditoriaRepository;
		this.notificacionService = notificacionService;
		this.actividadService = actividadService;
		this.maxTamanoBytes = maxTamanoBytes;
		this.tiposMimePermitidos = Set.of(tiposMimePermitidosCsv.split(","));
	}

	@Transactional
	public EvidenciaResponse subir(
			MultipartFile archivo,
			Long faseId,
			ContextoEvidencia contexto,
			Long cicloId,
			String descripcion,
			Long usuarioId) {
		String descripcionNormalizada = normalizarDescripcion(descripcion);
		faseService.registrarEdicion(faseId);
		Fase fase = faseRepository.findById(faseId).orElseThrow(() -> new FaseNoEncontradaException(faseId));
		validarMpaNoBloqueado(fase, contexto);
		validarArchivo(archivo);

		byte[] contenido;
		try {
			contenido = archivo.getBytes();
		} catch (IOException ex) {
			throw new UncheckedIOException("No se pudo leer el archivo subido", ex);
		}
		EvidenciaResponse subida = guardar(
				fase,
				faseId,
				contexto,
				cicloId,
				descripcionNormalizada,
				usuarioId,
				contenido,
				archivo.getOriginalFilename(),
				archivo.getContentType());
		registrarArchivo(TipoActividad.ARCHIVO_SUBIDO, subida);
		return subida;
	}

	/**
	 * Igual que {@link #subir(MultipartFile, Long, ContextoEvidencia, Long, String, Long)}, sin descripción, para cuando el
	 * llamador ya leyó los bytes del archivo por su cuenta (evita leer el mismo {@code MultipartFile}
	 * dos veces — ver {@code MuestreoService.subirPoblacion}, que necesita los bytes para parsear el
	 * Excel antes de guardarlo también como evidencia).
	 */
	@Transactional
	public EvidenciaResponse subir(
			byte[] contenido,
			String nombreArchivo,
			String tipoMime,
			Long faseId,
			ContextoEvidencia contexto,
			Long cicloId,
			Long usuarioId) {
		faseService.registrarEdicion(faseId);
		Fase fase = faseRepository.findById(faseId).orElseThrow(() -> new FaseNoEncontradaException(faseId));
		validarMpaNoBloqueado(fase, contexto);
		validarArchivo(contenido, tipoMime);
		return guardar(fase, faseId, contexto, cicloId, null, usuarioId, contenido, nombreArchivo, tipoMime);
	}

	/**
	 * Los contextos que llevan su propio manejo de versiones, y por eso no admiten "versión nueva": la población del
	 * muestreo se vuelve a cargar por su flujo (se parsea), y el MPA ya es una lista de versiones subidas.
	 */
	public static final Set<ContextoEvidencia> SIN_VERSIONES = EnumSet.of(
			ContextoEvidencia.POBLACION_MUESTREO,
			ContextoEvidencia.MPA_BORRADOR,
			ContextoEvidencia.MPA_FINAL,
			// V65: no tiene sub-fase, que es de donde una versión nueva sale; se quita y se sube otro.
			ContextoEvidencia.HALLAZGO);

	/**
	 * Una versión nueva de un archivo (pedido de auditoría, 2026-09-30): cualquier miembro, aunque el archivo lo haya
	 * subido otro. La nueva hereda sub-fase, contexto y ciclo; la descripción también, salvo que se mande otra. La
	 * anterior queda reemplazada —fuera del listado, dentro del historial— y a quien la subió se le avisa si no fue él.
	 * Queda en la bitácora como {@code EVIDENCIA_NUEVA_VERSION}.
	 */
	@Transactional
	@Auditable(accion = "EVIDENCIA_NUEVA_VERSION")
	public EvidenciaResponse subirNuevaVersion(Long id, MultipartFile archivo, String descripcion, Long usuarioId) {
		Evidencia anterior = obtenerEvidencia(id);
		if (SIN_VERSIONES.contains(anterior.getContexto())) {
			throw new VersionEvidenciaException("Este archivo no admite versiones nuevas: se reemplaza desde su propia pantalla.");
		}
		if (anterior.getReemplazadaEn() != null) {
			throw new VersionEvidenciaException(
					"Ya hay una versión más nueva de este archivo. Actualiza la lista y súbela sobre la vigente.");
		}
		String descripcionNueva = normalizarDescripcion(descripcion);
		Fase fase = faseRepository.findById(anterior.getFaseId())
				.orElseThrow(() -> new FaseNoEncontradaException(anterior.getFaseId()));
		faseService.registrarEdicion(fase.getId());
		validarArchivo(archivo);
		byte[] contenido;
		try {
			contenido = archivo.getBytes();
		} catch (IOException ex) {
			throw new UncheckedIOException("No se pudo leer el archivo subido", ex);
		}

		anterior.setReemplazadaEn(OffsetDateTime.now());
		evidenciaRepository.saveAndFlush(anterior);
		EvidenciaResponse nueva;
		try {
			nueva = guardar(
					fase,
					fase.getId(),
					anterior.getContexto(),
					anterior.getCicloId(),
					descripcionNueva != null ? descripcionNueva : anterior.getDescripcion(),
					usuarioId,
					contenido,
					archivo.getOriginalFilename(),
					archivo.getContentType(),
					anterior);
		} catch (DataIntegrityViolationException ex) {
			// uq_evidencia_sucesora: otra persona subió una versión de la misma en el mismo instante.
			throw new VersionEvidenciaException(
					"Otra persona acaba de subir una versión nueva de este archivo. Actualiza la lista y vuelve a intentarlo.");
		}
		registrarArchivo(TipoActividad.ARCHIVO_NUEVA_VERSION, nueva);
		if (!anterior.getSubidoPor().equals(usuarioId)) {
			notificacionService.notificar(
					anterior.getSubidoPor(),
					anterior.getProyectoId(),
					anterior.getFaseId(),
					"Se subió una versión nueva (v" + nueva.version() + ") de tu archivo «" + anterior.getNombreArchivo()
							+ "» en la fase " + fase.getCodigo() + ".");
		}
		return nueva;
	}

	/** Las versiones de un archivo, de la más nueva a la original, sin las borradas (V38). */
	public List<EvidenciaResponse> versiones(Long id) {
		Evidencia actual = obtenerEvidencia(id);
		// Se sube hasta la vigente, por si se pidió el historial desde una versión vieja.
		for (int i = 0; i < 1000; i++) {
			Optional<Evidencia> sucesora = evidenciaRepository.findByAnteriorIdAndEliminadoEnIsNull(actual.getId());
			if (sucesora.isEmpty()) {
				break;
			}
			actual = sucesora.get();
		}
		List<EvidenciaResponse> versiones = new java.util.ArrayList<>();
		Evidencia v = actual;
		while (v != null) {
			versiones.add(EvidenciaResponse.desde(v));
			v = v.getAnteriorId() == null ? null : evidenciaRepository.findByIdAndEliminadoEnIsNull(v.getAnteriorId()).orElse(null);
		}
		return versiones;
	}

	private EvidenciaResponse guardar(
			Fase fase,
			Long faseId,
			ContextoEvidencia contexto,
			Long cicloId,
			String descripcion,
			Long usuarioId,
			byte[] contenido,
			String nombreArchivo,
			String tipoMime) {
		return guardar(fase, faseId, contexto, cicloId, descripcion, usuarioId, contenido, nombreArchivo, tipoMime, null);
	}

	private EvidenciaResponse guardar(
			Fase fase,
			Long faseId,
			ContextoEvidencia contexto,
			Long cicloId,
			String descripcion,
			Long usuarioId,
			byte[] contenido,
			String nombreArchivo,
			String tipoMime,
			Evidencia anterior) {
		nombreArchivo = NombreArchivoSeguro.limpiar(nombreArchivo);
		String rutaObjeto =
				"proyecto/%d/fase/%s/%s-%s".formatted(fase.getProyectoId(), fase.getCodigo(), UUID.randomUUID(), nombreArchivo);
		String urlStorage = storageService.subir(rutaObjeto, contenido, tipoMime);

		Evidencia evidencia = new Evidencia();
		evidencia.setProyectoId(fase.getProyectoId());
		evidencia.setFaseId(faseId);
		evidencia.setCicloId(resolverCicloId(cicloId, fase.getProyectoId()));
		evidencia.setContexto(contexto);
		evidencia.setNombreArchivo(nombreArchivo);
		evidencia.setDescripcion(descripcion);
		evidencia.setUrlStorage(urlStorage);
		evidencia.setTipoMime(tipoMime);
		evidencia.setTamanoBytes((long) contenido.length);
		evidencia.setSubidoPor(usuarioId);
		if (anterior != null) {
			evidencia.setAnteriorId(anterior.getId());
			evidencia.setVersion((short) (anterior.getVersion() + 1));
		}
		return EvidenciaResponse.desde(evidenciaRepository.saveAndFlush(evidencia));
	}

	/**
	 * Un archivo subido a un hallazgo (V65, P6): mismas validaciones de tamaño y tipo, pero sin sub-fase (no la pasa a
	 * «En proceso» ni depende de su estado). Lo vincula y lo registra en la bitácora {@code HallazgoArchivoService}.
	 */
	@Transactional
	public Evidencia subirParaHallazgo(MultipartFile archivo, Long proyectoId, Long usuarioId) {
		validarArchivo(archivo);
		byte[] contenido;
		try {
			contenido = archivo.getBytes();
		} catch (IOException ex) {
			throw new UncheckedIOException("No se pudo leer el archivo subido", ex);
		}
		String nombreArchivo = NombreArchivoSeguro.limpiar(archivo.getOriginalFilename());
		String rutaObjeto = "proyecto/%d/hallazgos/%s-%s".formatted(proyectoId, UUID.randomUUID(), nombreArchivo);
		Evidencia evidencia = new Evidencia();
		evidencia.setProyectoId(proyectoId);
		evidencia.setContexto(ContextoEvidencia.HALLAZGO);
		evidencia.setNombreArchivo(nombreArchivo);
		evidencia.setUrlStorage(storageService.subir(rutaObjeto, contenido, archivo.getContentType()));
		evidencia.setTipoMime(archivo.getContentType());
		evidencia.setTamanoBytes((long) contenido.length);
		evidencia.setSubidoPor(usuarioId);
		return evidenciaRepository.saveAndFlush(evidencia);
	}

	/**
	 * El borrado lógico de un archivo de hallazgo al quitarlo de su hallazgo (o al borrar el hallazgo), por cualquier
	 * miembro: el hallazgo es del equipo. Solo para {@code HALLAZGO}, que no tienen sub-fase ni versiones.
	 */
	@Transactional
	public void eliminarDeHallazgo(Evidencia evidencia, Long usuarioId) {
		if (evidencia.getContexto() != ContextoEvidencia.HALLAZGO || evidencia.getEliminadoEn() != null) {
			return;
		}
		evidencia.setEliminadoEn(OffsetDateTime.now());
		evidencia.setEliminadoPor(usuarioId);
		evidenciaRepository.save(evidencia);
	}

	public List<EvidenciaResponse> listarPorProyecto(
			Long proyectoId, ContextoEvidencia contexto, Long cicloId, Long faseId) {
		return evidenciaRepository.buscar(proyectoId, contexto, cicloId, faseId).stream()
				.map(EvidenciaResponse::desde)
				.toList();
	}

	// En blanco vale lo mismo que no mandarla: así el listado no muestra una descripción vacía.
	private static String normalizarDescripcion(String descripcion) {
		if (descripcion == null || descripcion.isBlank()) {
			return null;
		}
		String recortada = descripcion.strip();
		if (recortada.length() > MAX_DESCRIPCION) {
			throw new DescripcionDemasiadoLargaException(MAX_DESCRIPCION);
		}
		return recortada;
	}

	private Long resolverCicloId(Long cicloId, Long proyectoId) {
		if (cicloId == null) {
			return null;
		}
		return cicloAuditoriaRepository
				.findById(cicloId)
				.filter(ciclo -> ciclo.getProyectoId().equals(proyectoId))
				.orElseThrow(() -> new CicloAuditoriaNoEncontradoException(cicloId))
				.getId();
	}

	public DescargaEvidencia descargar(Long id) {
		Evidencia evidencia = obtenerEvidencia(id);
		return storageService
				.generarUrlFirmada(evidencia.getUrlStorage())
				.map(url -> new DescargaEvidencia(Optional.of(url), null, evidencia.getTipoMime(), evidencia.getNombreArchivo()))
				.orElseGet(() -> new DescargaEvidencia(
						Optional.empty(),
						storageService.leer(evidencia.getUrlStorage()),
						evidencia.getTipoMime(),
						evidencia.getNombreArchivo()));
	}

	/**
	 * Borrado lógico (2026-09-22): {@code eliminado_en}/{@code eliminado_por} se marcan y nada más. El archivo
	 * <b>no</b> se toca en el storage —a propósito, ver V28— y la fila sigue en la base; solo deja de aparecer
	 * en el listado y en los anexos del MPA ({@link EvidenciaRepository#buscar}), y deja de poder descargarse o
	 * volver a borrarse ({@link #obtenerEvidencia} la filtra igual que a una que nunca existió).
	 *
	 * <p>Quién puede llamar a esto ya lo decidió el borde HTTP: {@code ProyectoSecurity.esAutorDeEvidencia}
	 * exige que {@code usuarioId} sea quien la subió. Acá no se vuelve a comprobar —doble validación de lo
	 * mismo, en capas distintas, es la fuente más común de que una diga una cosa y la otra otra— pero si
	 * algún día esto se llama desde otro lado que no sea el controlador, hay que repensar esa confianza.
	 *
	 * <p>{@code @Auditable} (2026-09-22): queda en la bitácora que ven los administradores, igual que preparar
	 * una fase o borrar un proyecto. Devuelve {@link EvidenciaResponse} —no {@code void}— justamente para que
	 * eso funcione bien: {@code AuditoriaLogAspect} saca el {@code proyectoId} del valor devuelto
	 * ({@code TieneProyectoId}), y como acá la fila sigue existiendo después de borrar (es lógico, no físico),
	 * no hay el problema que sí tiene {@code ProyectoService.eliminar} —ese borra la fila de verdad, así que
	 * para cuando el aspecto se ejecuta ya no hay de dónde sacar el proyecto y ese log queda con
	 * {@code proyecto_id = null}—. Acá el registro sale completo, filtrable por proyecto como cualquier otro.
	 */
	@Transactional
	@Auditable(accion = "EVIDENCIA_ELIMINADA")
	public EvidenciaResponse eliminar(Long id, Long usuarioId) {
		Evidencia evidencia = obtenerEvidencia(id);
		// Con versiones (V38) se borra la vigente, y la anterior vuelve a serlo: borrar una vieja dejaría un hueco.
		if (evidencia.getReemplazadaEn() != null) {
			throw new VersionEvidenciaException("Solo se puede borrar la versión vigente de un archivo.");
		}
		if (evidencia.getFaseId() != null) {
			faseService.registrarEdicion(evidencia.getFaseId());
			faseRepository.findById(evidencia.getFaseId())
					.ifPresent(fase -> validarMpaNoBloqueado(fase, evidencia.getContexto()));
		}
		evidencia.setEliminadoEn(OffsetDateTime.now());
		evidencia.setEliminadoPor(usuarioId);
		if (evidencia.getAnteriorId() != null) {
			evidenciaRepository.findByIdAndEliminadoEnIsNull(evidencia.getAnteriorId())
					.ifPresent(anterior -> anterior.setReemplazadaEn(null));
		}
		EvidenciaResponse borrada = EvidenciaResponse.desde(evidenciaRepository.save(evidencia));
		registrarArchivo(TipoActividad.ARCHIVO_BORRADO, borrada);
		return borrada;
	}

	/** En la bitácora del proyecto (V59), con el nombre del archivo y de su ciclo copiados. */
	private void registrarArchivo(TipoActividad tipo, EvidenciaResponse e) {
		String ciclo = e.cicloId() == null
				? null
				: cicloAuditoriaRepository.findById(e.cicloId()).map(CicloAuditoria::getNombre).orElse(null);
		actividadService.registrar(e.proyectoId(), e.faseId(), tipo,
				"nombre", e.nombreArchivo(), "ciclo", ciclo, "version", e.version() > 1 ? (int) e.version() : null);
	}

	/**
	 * Con la sub-fase preparada, la versión final del MPA ya no se toca (decisión del usuario, 2026-09-16): lo que se
	 * entregó a revisión es lo que el revisor lee. Aprobada ya lo impide {@code validarNoAprobada}; observada vuelve a
	 * poder cambiarse. Ver {@code MpaService}.
	 */
	private void validarMpaNoBloqueado(Fase fase, ContextoEvidencia contexto) {
		if (contexto == ContextoEvidencia.MPA_FINAL && fase.getEstado() == EstadoFase.PREPARADO) {
			// REVISADO y APROBADO ya los rechaza validarNoAprobada.
			throw new MpaBloqueadoException();
		}
	}

	private Evidencia obtenerEvidencia(Long id) {
		return evidenciaRepository.findByIdAndEliminadoEnIsNull(id).orElseThrow(() -> new EvidenciaNoEncontradaException(id));
	}

	private void validarArchivo(MultipartFile archivo) {
		if (archivo == null || archivo.isEmpty()) {
			throw new ArchivoInvalidoException("El archivo está vacío");
		}
		validarTamanoYTipo(archivo.getSize(), archivo.getContentType());
	}

	private void validarArchivo(byte[] contenido, String tipoMime) {
		if (contenido == null || contenido.length == 0) {
			throw new ArchivoInvalidoException("El archivo está vacío");
		}
		validarTamanoYTipo(contenido.length, tipoMime);
	}

	private void validarTamanoYTipo(long tamanoBytes, String tipoMime) {
		if (tamanoBytes > maxTamanoBytes) {
			throw new ArchivoInvalidoException(
					"El archivo supera el tamaño máximo permitido (%d bytes)".formatted(maxTamanoBytes));
		}
		if (!tiposMimePermitidos.contains(tipoMime)) {
			throw new ArchivoInvalidoException("Tipo de archivo no permitido: " + tipoMime);
		}
	}
}
