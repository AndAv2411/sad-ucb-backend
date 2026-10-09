package bo.edu.ucb.saducb.modules.diccionario.service;

import bo.edu.ucb.saducb.common.exception.ArchivoInvalidoException;
import bo.edu.ucb.saducb.common.exception.DiccionarioDocumentoNoEncontradoException;
import bo.edu.ucb.saducb.modules.diccionario.dto.DiccionarioDocumentoResponse;
import bo.edu.ucb.saducb.modules.diccionario.entity.CategoriaDiccionario;
import bo.edu.ucb.saducb.modules.diccionario.entity.DiccionarioDocumento;
import bo.edu.ucb.saducb.modules.diccionario.entity.EstadoIndexacionIa;
import bo.edu.ucb.saducb.modules.diccionario.repository.DiccionarioDocumentoRepository;
import bo.edu.ucb.saducb.shared.ia.EstadoBaseIa;
import bo.edu.ucb.saducb.shared.ia.IaClient;
import bo.edu.ucb.saducb.shared.storage.StorageService;
import org.springframework.stereotype.Service;

/**
 * Base de conocimiento de la IA (RAG), gestionada desde el diccionario: el ADMINISTRADOR elige qué documentos
 * consulta la IA. El servicio de IA los fragmenta e indexa en nia_fragmento —es el único que escribe esa
 * tabla—; acá solo se lleva el estado de cada documento.
 *
 * <p>La indexación corre dentro de la misma petición y no en segundo plano: en Cloud Run, con la CPU asignada
 * solo durante las peticiones, lo que se ejecuta después de responder se queda casi sin CPU.
 *
 * <p>Sin {@code @Transactional} a propósito: la llamada al servicio de IA puede tardar minutos y no se sostiene
 * una transacción abierta mientras tanto. Cada cambio de estado se confirma por separado, así INDEXANDO se ve
 * mientras dura y un ERROR queda guardado aunque la petición termine en error.
 */
@Service
public class DiccionarioIaService {

	private final DiccionarioDocumentoRepository diccionarioDocumentoRepository;
	private final StorageService storageService;
	private final IaClient iaClient;

	public DiccionarioIaService(
			DiccionarioDocumentoRepository diccionarioDocumentoRepository, StorageService storageService, IaClient iaClient) {
		this.diccionarioDocumentoRepository = diccionarioDocumentoRepository;
		this.storageService = storageService;
		this.iaClient = iaClient;
	}

	/** Incorpora el documento a la base de la IA, o lo reindexa si ya estaba. */
	public DiccionarioDocumentoResponse incorporar(Long id) {
		DiccionarioDocumento documento = obtenerDocumento(id);
		if (!documento.admiteIa()) {
			throw new ArchivoInvalidoException(documento.getCategoria() == CategoriaDiccionario.VIDEO
					? "Los videos no se pueden incorporar a la base de la IA: solo documentos PDF o Word (.docx)"
					: "Solo se pueden incorporar a la base de la IA documentos PDF o Word (.docx)");
		}
		byte[] contenido = storageService.leer(documento.getUrlStorage());

		// Mientras dura, y si falla, se conserva el conteo anterior: el servicio reemplaza los fragmentos de forma
		// atómica, así que hasta que termine bien la IA sigue usando los de la indexación previa.
		Integer fragmentosAnteriores = documento.getFragmentosIa();
		diccionarioDocumentoRepository.actualizarEstadoIa(id, EstadoIndexacionIa.INDEXANDO, fragmentosAnteriores);
		try {
			int fragmentos = iaClient.indexarDocumento(
					id, nombreArchivo(documento), documento.getNombre(), contenido, documento.tipoMimeEfectivo());
			diccionarioDocumentoRepository.actualizarEstadoIa(id, EstadoIndexacionIa.INDEXADO, fragmentos);
		} catch (RuntimeException ex) {
			diccionarioDocumentoRepository.actualizarEstadoIa(id, EstadoIndexacionIa.ERROR, fragmentosAnteriores);
			throw ex;
		}
		return recargar(id);
	}

	/** Qué hay en la base de conocimientos, según el servicio de IA (2026-10-08). 503 si no está disponible. */
	public EstadoBaseIa estadoBase() {
		return iaClient.estadoBase();
	}

	/** Retira el documento de la base de la IA. Sobre uno que no estaba incorporado no hace nada. */
	public DiccionarioDocumentoResponse retirar(Long id) {
		DiccionarioDocumento documento = obtenerDocumento(id);
		if (puedeTenerFragmentos(documento)) {
			iaClient.retirarDocumento(id);
		}
		if (documento.getEstadoIa() != null) {
			diccionarioDocumentoRepository.actualizarEstadoIa(id, null, null);
		}
		return recargar(id);
	}

	/**
	 * Si el servicio de IA puede tener fragmentos de este documento. No los tiene si nunca se incorporó, ni si su
	 * única indexación falló: un fallo deja los fragmentos anteriores, y ahí no había. Así un documento en ERROR
	 * se puede retirar aunque la IA esté caída.
	 */
	private static boolean puedeTenerFragmentos(DiccionarioDocumento documento) {
		if (documento.getEstadoIa() == null) {
			return false;
		}
		return documento.getEstadoIa() != EstadoIndexacionIa.ERROR || documento.getFragmentosIa() != null;
	}

	private static String nombreArchivo(DiccionarioDocumento documento) {
		return documento.getNombreArchivoOriginal() != null ? documento.getNombreArchivoOriginal() : documento.getNombre();
	}

	private DiccionarioDocumento obtenerDocumento(Long id) {
		return diccionarioDocumentoRepository.findById(id).orElseThrow(() -> new DiccionarioDocumentoNoEncontradoException(id));
	}

	private DiccionarioDocumentoResponse recargar(Long id) {
		return DiccionarioDocumentoResponse.desde(obtenerDocumento(id));
	}
}
