package bo.edu.ucb.saducb.modules.diccionario.service;

import bo.edu.ucb.saducb.common.exception.ArchivoInvalidoException;
import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import bo.edu.ucb.saducb.common.exception.DiccionarioDocumentoNoEncontradoException;
import bo.edu.ucb.saducb.modules.diccionario.dto.DiccionarioDocumentoResponse;
import bo.edu.ucb.saducb.modules.diccionario.dto.DiccionarioDocumentoUpdateRequest;
import bo.edu.ucb.saducb.modules.diccionario.dto.UsoIaResponse;
import bo.edu.ucb.saducb.modules.diccionario.entity.CategoriaDiccionario;
import bo.edu.ucb.saducb.modules.diccionario.entity.DiccionarioDocumento;
import bo.edu.ucb.saducb.modules.diccionario.repository.DiccionarioDocumentoRepository;
import bo.edu.ucb.saducb.shared.ia.UsoIa;
import bo.edu.ucb.saducb.shared.storage.StorageService;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import bo.edu.ucb.saducb.shared.storage.NombreArchivoSeguro;
import bo.edu.ucb.saducb.shared.storage.NombreArchivoSeguro;
import bo.edu.ucb.saducb.shared.storage.NombreArchivoSeguro;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class DiccionarioDocumentoService {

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
			CategoriaDiccionario categoria,
			String nombre,
			String descripcion,
			String detalle,
			MultipartFile archivo,
			String url,
			Long usuarioId) {
		DiccionarioDocumento documento = new DiccionarioDocumento();
		documento.setCategoria(categoria);
		asignarTextos(documento, nombre, descripcion, detalle);
		documento.setSubidoPor(usuarioId);

		if (categoria == CategoriaDiccionario.VIDEO) {
			if (url == null || url.isBlank()) {
				throw new ArchivoInvalidoException("Los documentos de categoría VIDEO requieren una url");
			}
			if (archivo != null && !archivo.isEmpty()) {
				throw new ArchivoInvalidoException("No se debe adjuntar un archivo para categoría VIDEO, solo la url");
			}
			documento.setUrlStorage(urlDeVideo(url));
		} else {
			validarArchivo(archivo);
			String rutaObjeto = "diccionario/%s-%s".formatted(UUID.randomUUID(), NombreArchivoSeguro.limpiar(archivo.getOriginalFilename()));
			documento.setUrlStorage(storageService.subir(rutaObjeto, leerBytes(archivo), archivo.getContentType()));
			documento.setTipoMime(archivo.getContentType());
			documento.setNombreArchivoOriginal(archivo.getOriginalFilename());
		}

		diccionarioDocumentoRepository.save(documento);
		return DiccionarioDocumentoResponse.desde(documento);
	}

	/**
	 * Edición de los datos de una entrada (2026-09-28). No toca el archivo ni la categoría —ver
	 * {@link DiccionarioDocumentoUpdateRequest}—, y por eso tampoco el estado en la base de conocimientos de la
	 * IA: el servicio de IA fragmenta el archivo, no el nombre ni la descripción, así que un documento indexado
	 * sigue indexado y con los mismos fragmentos.
	 */
	@Transactional
	public DiccionarioDocumentoResponse actualizar(Long id, DiccionarioDocumentoUpdateRequest request) {
		DiccionarioDocumento documento = obtenerDocumento(id);
		asignarTextos(documento, request.nombre(), request.descripcion(), request.detalle());
		if (documento.getCategoria() == CategoriaDiccionario.VIDEO) {
			if (request.url() == null || request.url().isBlank()) {
				throw new CampoInvalidoException("url", "Pega el enlace del video");
			}
			documento.setUrlStorage(urlDeVideo(request.url()));
		} else if (request.url() != null && !request.url().isBlank()) {
			throw new CampoInvalidoException(
					"url", "Un documento no tiene enlace. Para cambiar el archivo, elimínalo y agrégalo de nuevo");
		}
		return DiccionarioDocumentoResponse.desde(diccionarioDocumentoRepository.save(documento));
	}

	/**
	 * Las mismas reglas para el alta y la edición. El alta llega por multipart, donde un {@code @Size} en el
	 * parámetro no se traduce a 400 sino a 500, así que se valida acá.
	 *
	 * <p>Antes del 2026-09-28 el alta no validaba nada de esto: un nombre de más de 200 caracteres llegaba a la
	 * base y respondía 500. Se corrigió al agregar la edición, para que las dos puertas digan lo mismo.
	 */
	private static void asignarTextos(DiccionarioDocumento documento, String nombre, String seccion, String detalle) {
		if (nombre == null || nombre.isBlank()) {
			throw new CampoInvalidoException("nombre", "El nombre es obligatorio");
		}
		String nombreLimpio = nombre.trim();
		if (nombreLimpio.length() > 200) {
			throw new CampoInvalidoException("nombre", "Máximo 200 caracteres");
		}
		String seccionLimpia = vacioANull(seccion);
		if (seccionLimpia != null && seccionLimpia.length() > 80) {
			throw new CampoInvalidoException("descripcion", "Máximo 80 caracteres");
		}
		String detalleLimpio = vacioANull(detalle);
		if (detalleLimpio != null && detalleLimpio.length() > 5000) {
			throw new CampoInvalidoException("detalle", "Máximo 5000 caracteres");
		}
		documento.setNombre(nombreLimpio);
		documento.setDescripcion(seccionLimpia);
		documento.setDetalle(detalleLimpio);
	}

	/**
	 * Solo http y https. El frontend ya lo exigía, pero el backend aceptaba cualquier cosa, incluido un
	 * {@code javascript:}, que al usarse como enlace ejecutaría código en el navegador de quien lo abre.
	 */
	private static String urlDeVideo(String url) {
		String limpia = url.trim();
		if (limpia.length() > 500) {
			throw new CampoInvalidoException("url", "Máximo 500 caracteres");
		}
		String minusculas = limpia.toLowerCase(java.util.Locale.ROOT);
		if (!minusculas.startsWith("https://") && !minusculas.startsWith("http://")) {
			throw new CampoInvalidoException("url", "El enlace tiene que empezar con http:// o https://");
		}
		return limpia;
	}

	private static String vacioANull(String texto) {
		return texto == null || texto.isBlank() ? null : texto.trim();
	}

	public DescargaDiccionario descargar(Long id) {
		DiccionarioDocumento documento = obtenerDocumento(id);
		if (documento.getCategoria() == CategoriaDiccionario.VIDEO) {
			throw new ArchivoInvalidoException("Este documento es un enlace externo, no tiene descarga");
		}
		String tipoMime = documento.tipoMimeEfectivo();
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

	/**
	 * En qué sugerencias de la IA se consulta el documento (V60, pedido del autor). Se guardan en el orden del catálogo
	 * y sin repetir; un código que no existe es 400. <b>Todos los usos del catálogo se guardan como la lista vacía</b>:
	 * «en todas», así una IA que se agregue después también lo consulta. Elegirlos uno por uno no debería dejarlo
	 * afuera de la siguiente.
	 */
	@Transactional
	public DiccionarioDocumentoResponse cambiarUsosIa(Long id, List<String> usos) {
		DiccionarioDocumento documento = obtenerDocumento(id);
		Set<String> pedidos = new java.util.HashSet<>();
		for (String uso : usos) {
			String codigo = uso == null ? "" : uso.strip();
			if (Arrays.stream(UsoIa.values()).noneMatch(u -> u.name().equals(codigo))) {
				throw new CampoInvalidoException("usos", "no existe el uso «" + codigo + "»");
			}
			pedidos.add(codigo);
		}
		List<String> ordenados = Arrays.stream(UsoIa.values()).map(UsoIa::name).filter(pedidos::contains).toList();
		documento.setUsosIa(new ArrayList<>(ordenados.size() == UsoIa.values().length ? List.of() : ordenados));
		return DiccionarioDocumentoResponse.desde(diccionarioDocumentoRepository.saveAndFlush(documento));
	}

	/** El catálogo, para la pantalla: el código y cómo se llama. */
	public List<UsoIaResponse> usosIa() {
		return Arrays.stream(UsoIa.values()).map(u -> new UsoIaResponse(u.name(), u.getEtiqueta())).toList();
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
