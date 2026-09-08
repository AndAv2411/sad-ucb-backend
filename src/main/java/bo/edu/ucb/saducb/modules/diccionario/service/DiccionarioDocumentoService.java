package bo.edu.ucb.saducb.modules.diccionario.service;

import bo.edu.ucb.saducb.common.exception.ArchivoInvalidoException;
import bo.edu.ucb.saducb.common.exception.DiccionarioDocumentoNoEncontradoException;
import bo.edu.ucb.saducb.modules.diccionario.dto.DiccionarioDocumentoResponse;
import bo.edu.ucb.saducb.modules.diccionario.entity.CategoriaDiccionario;
import bo.edu.ucb.saducb.modules.diccionario.entity.DiccionarioDocumento;
import bo.edu.ucb.saducb.modules.diccionario.repository.DiccionarioDocumentoRepository;
import bo.edu.ucb.saducb.shared.storage.StorageService;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class DiccionarioDocumentoService {

	private static final Map<String, String> MIME_POR_EXTENSION = Map.of(
			"pdf", "application/pdf",
			"doc", "application/msword",
			"docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
			"xls", "application/vnd.ms-excel",
			"xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

	private final DiccionarioDocumentoRepository diccionarioDocumentoRepository;
	private final StorageService storageService;
	private final Set<String> tiposMimePermitidos;

	public DiccionarioDocumentoService(
			DiccionarioDocumentoRepository diccionarioDocumentoRepository,
			StorageService storageService,
			@Value("${sad-ucb.diccionario.tipos-mime-permitidos}") String tiposMimePermitidosCsv) {
		this.diccionarioDocumentoRepository = diccionarioDocumentoRepository;
		this.storageService = storageService;
		this.tiposMimePermitidos = Set.of(tiposMimePermitidosCsv.split(","));
	}

	@Transactional(readOnly = true)
	public List<DiccionarioDocumentoResponse> listar(CategoriaDiccionario categoria) {
		List<DiccionarioDocumento> documentos = categoria == null
				? diccionarioDocumentoRepository.findAllByOrderBySubidoEnDesc()
				: diccionarioDocumentoRepository.findByCategoriaOrderBySubidoEnDesc(categoria);
		return documentos.stream().map(DiccionarioDocumentoResponse::desde).toList();
	}

	@Transactional
	public DiccionarioDocumentoResponse subir(
			CategoriaDiccionario categoria, String nombre, String descripcion, MultipartFile archivo, String url, Long usuarioId) {
		DiccionarioDocumento documento = new DiccionarioDocumento();
		documento.setCategoria(categoria);
		documento.setNombre(nombre);
		documento.setDescripcion(descripcion);
		documento.setSubidoPor(usuarioId);

		if (categoria == CategoriaDiccionario.VIDEO) {
			if (url == null || url.isBlank()) {
				throw new ArchivoInvalidoException("Los documentos de categoría VIDEO requieren una url");
			}
			if (archivo != null && !archivo.isEmpty()) {
				throw new ArchivoInvalidoException("No se debe adjuntar un archivo para categoría VIDEO, solo la url");
			}
			documento.setUrlStorage(url.trim());
		} else {
			validarArchivo(archivo);
			String rutaObjeto = "diccionario/%s-%s".formatted(UUID.randomUUID(), archivo.getOriginalFilename());
			documento.setUrlStorage(storageService.subir(rutaObjeto, leerBytes(archivo), archivo.getContentType()));
			documento.setTipoMime(archivo.getContentType());
			documento.setNombreArchivoOriginal(archivo.getOriginalFilename());
		}

		diccionarioDocumentoRepository.save(documento);
		return DiccionarioDocumentoResponse.desde(documento);
	}

	public DescargaDiccionario descargar(Long id) {
		DiccionarioDocumento documento = obtenerDocumento(id);
		if (documento.getCategoria() == CategoriaDiccionario.VIDEO) {
			throw new ArchivoInvalidoException("Este documento es un enlace externo, no tiene descarga");
		}
		String tipoMime = documento.getTipoMime() != null
				? documento.getTipoMime()
				: MIME_POR_EXTENSION.getOrDefault(extension(documento.getNombre()), "application/octet-stream");
		String nombreDescarga = nombreParaDescarga(documento);
		return storageService
				.generarUrlFirmada(documento.getUrlStorage())
				.map(urlFirmada -> new DescargaDiccionario(Optional.of(urlFirmada), null, tipoMime, nombreDescarga))
				.orElseGet(() -> new DescargaDiccionario(
						Optional.empty(), storageService.leer(documento.getUrlStorage()), tipoMime, nombreDescarga));
	}

	@Transactional
	public void eliminar(Long id) {
		DiccionarioDocumento documento = obtenerDocumento(id);
		if (documento.getCategoria() == CategoriaDiccionario.DOCUMENTO) {
			storageService.borrar(documento.getUrlStorage());
		}
		diccionarioDocumentoRepository.delete(documento);
	}

	private DiccionarioDocumento obtenerDocumento(Long id) {
		return diccionarioDocumentoRepository.findById(id).orElseThrow(() -> new DiccionarioDocumentoNoEncontradoException(id));
	}

	private void validarArchivo(MultipartFile archivo) {
		if (archivo == null || archivo.isEmpty()) {
			throw new ArchivoInvalidoException("El archivo está vacío");
		}
		if (!tiposMimePermitidos.contains(archivo.getContentType())) {
			throw new ArchivoInvalidoException("Tipo de archivo no permitido: " + archivo.getContentType());
		}
	}

	private byte[] leerBytes(MultipartFile archivo) {
		try {
			return archivo.getBytes();
		} catch (IOException ex) {
			throw new ArchivoInvalidoException("No se pudo leer el archivo subido: " + ex.getMessage());
		}
	}

	// El nombre visible del registro (elegido por quien sube) es lo que se muestra, pero no
	// necesariamente trae la extensión real — se le pega la del archivo original guardado en
	// nombreArchivoOriginal para que el archivo baje reconocible por el sistema operativo. Filas
	// subidas antes de que existiera esa columna no la tienen: quedan igual que antes, sin extensión.
	private String nombreParaDescarga(DiccionarioDocumento documento) {
		String extension = extension(documento.getNombreArchivoOriginal());
		return extension.isEmpty() ? documento.getNombre() : documento.getNombre() + "." + extension;
	}

	private String extension(String nombreArchivo) {
		int puntoIdx = nombreArchivo == null ? -1 : nombreArchivo.lastIndexOf('.');
		return puntoIdx < 0 ? "" : nombreArchivo.substring(puntoIdx + 1).toLowerCase();
	}
}
