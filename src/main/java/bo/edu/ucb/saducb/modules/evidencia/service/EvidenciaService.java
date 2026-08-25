package bo.edu.ucb.saducb.modules.evidencia.service;

import bo.edu.ucb.saducb.common.exception.ArchivoInvalidoException;
import bo.edu.ucb.saducb.common.exception.EvidenciaNoEncontradaException;
import bo.edu.ucb.saducb.common.exception.FaseNoEncontradaException;
import bo.edu.ucb.saducb.modules.evidencia.dto.EvidenciaResponse;
import bo.edu.ucb.saducb.modules.evidencia.entity.ContextoEvidencia;
import bo.edu.ucb.saducb.modules.evidencia.entity.Evidencia;
import bo.edu.ucb.saducb.modules.evidencia.repository.EvidenciaRepository;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.shared.storage.StorageService;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class EvidenciaService {

	private final EvidenciaRepository evidenciaRepository;
	private final FaseRepository faseRepository;
	private final FaseService faseService;
	private final StorageService storageService;
	private final long maxTamanoBytes;
	private final Set<String> tiposMimePermitidos;

	public EvidenciaService(
			EvidenciaRepository evidenciaRepository,
			FaseRepository faseRepository,
			FaseService faseService,
			StorageService storageService,
			@Value("${sad-ucb.storage.max-tamano-bytes}") long maxTamanoBytes,
			@Value("${sad-ucb.storage.tipos-mime-permitidos}") String tiposMimePermitidosCsv) {
		this.evidenciaRepository = evidenciaRepository;
		this.faseRepository = faseRepository;
		this.faseService = faseService;
		this.storageService = storageService;
		this.maxTamanoBytes = maxTamanoBytes;
		this.tiposMimePermitidos = Set.of(tiposMimePermitidosCsv.split(","));
	}

	@Transactional
	public EvidenciaResponse subir(MultipartFile archivo, Long faseId, ContextoEvidencia contexto, Long usuarioId) {
		faseService.validarNoAprobada(faseId);
		Fase fase = faseRepository.findById(faseId).orElseThrow(() -> new FaseNoEncontradaException(faseId));
		validarArchivo(archivo);

		String rutaObjeto = "proyecto/%d/fase/%s/%s-%s"
				.formatted(fase.getProyectoId(), fase.getCodigo(), UUID.randomUUID(), archivo.getOriginalFilename());
		byte[] contenido;
		try {
			contenido = archivo.getBytes();
		} catch (IOException ex) {
			throw new UncheckedIOException("No se pudo leer el archivo subido", ex);
		}
		String urlStorage = storageService.subir(rutaObjeto, contenido, archivo.getContentType());

		Evidencia evidencia = new Evidencia();
		evidencia.setProyectoId(fase.getProyectoId());
		evidencia.setFaseId(faseId);
		evidencia.setContexto(contexto);
		evidencia.setNombreArchivo(archivo.getOriginalFilename());
		evidencia.setUrlStorage(urlStorage);
		evidencia.setTipoMime(archivo.getContentType());
		evidencia.setTamanoBytes(archivo.getSize());
		evidencia.setSubidoPor(usuarioId);
		return EvidenciaResponse.desde(evidenciaRepository.save(evidencia));
	}

	public List<EvidenciaResponse> listarPorProyecto(Long proyectoId, ContextoEvidencia contexto) {
		List<Evidencia> evidencias = contexto == null
				? evidenciaRepository.findByProyectoIdOrderBySubidoEnDesc(proyectoId)
				: evidenciaRepository.findByProyectoIdAndContextoOrderBySubidoEnDesc(proyectoId, contexto);
		return evidencias.stream().map(EvidenciaResponse::desde).toList();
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

	@Transactional
	public void eliminar(Long id) {
		Evidencia evidencia = obtenerEvidencia(id);
		if (evidencia.getFaseId() != null) {
			faseService.validarNoAprobada(evidencia.getFaseId());
		}
		storageService.borrar(evidencia.getUrlStorage());
		evidenciaRepository.delete(evidencia);
	}

	private Evidencia obtenerEvidencia(Long id) {
		return evidenciaRepository.findById(id).orElseThrow(() -> new EvidenciaNoEncontradaException(id));
	}

	private void validarArchivo(MultipartFile archivo) {
		if (archivo == null || archivo.isEmpty()) {
			throw new ArchivoInvalidoException("El archivo está vacío");
		}
		if (archivo.getSize() > maxTamanoBytes) {
			throw new ArchivoInvalidoException(
					"El archivo supera el tamaño máximo permitido (%d bytes)".formatted(maxTamanoBytes));
		}
		if (!tiposMimePermitidos.contains(archivo.getContentType())) {
			throw new ArchivoInvalidoException("Tipo de archivo no permitido: " + archivo.getContentType());
		}
	}
}
