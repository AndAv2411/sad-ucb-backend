package bo.edu.ucb.saducb.modules.diccionario.controller;

import bo.edu.ucb.saducb.modules.diccionario.dto.DiccionarioDocumentoResponse;
import bo.edu.ucb.saducb.modules.diccionario.dto.DiccionarioDocumentoUpdateRequest;
import bo.edu.ucb.saducb.modules.diccionario.dto.UsoIaResponse;
import bo.edu.ucb.saducb.modules.diccionario.dto.UsosIaRequest;
import bo.edu.ucb.saducb.modules.diccionario.entity.CategoriaDiccionario;
import bo.edu.ucb.saducb.modules.diccionario.service.DescargaDiccionario;
import bo.edu.ucb.saducb.modules.diccionario.service.DiccionarioDocumentoService;
import bo.edu.ucb.saducb.modules.diccionario.service.DiccionarioIaService;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import bo.edu.ucb.saducb.shared.ia.EstadoBaseIa;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/diccionario")
@Tag(
		name = "Diccionario",
		description = "Biblioteca de documentos y videos (plantillas, normativa, guías, tutoriales) y base de conocimiento de la IA")
@SecurityRequirement(name = "bearerAuth")
public class DiccionarioController {

	private final DiccionarioDocumentoService diccionarioDocumentoService;
	private final DiccionarioIaService diccionarioIaService;

	public DiccionarioController(
			DiccionarioDocumentoService diccionarioDocumentoService, DiccionarioIaService diccionarioIaService) {
		this.diccionarioDocumentoService = diccionarioDocumentoService;
		this.diccionarioIaService = diccionarioIaService;
	}

	@GetMapping
	@Operation(summary = "Listar el diccionario", description = "Abierto a cualquier usuario autenticado. Filtro opcional por categoría.")
	public List<DiccionarioDocumentoResponse> listar(@RequestParam(required = false) CategoriaDiccionario categoria) {
		return diccionarioDocumentoService.listar(categoria);
	}

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	@Operation(
			summary = "Agregar un documento o video",
			description = "categoria=DOCUMENTO sube un archivo; categoria=VIDEO requiere una url externa (no se sube archivo). "
					+ "descripcion es la sección que agrupa el listado (máx. 80); detalle, la descripción de texto libre "
					+ "(máx. 5000).")
	public DiccionarioDocumentoResponse subir(
			@RequestParam CategoriaDiccionario categoria,
			@RequestParam String nombre,
			@RequestParam(required = false) String descripcion,
			@RequestParam(required = false) String detalle,
			@RequestParam(required = false) MultipartFile archivo,
			@RequestParam(required = false) String url,
			@AuthenticationPrincipal CustomUserDetails principal) {
		return diccionarioDocumentoService.subir(
				categoria, nombre, descripcion, detalle, archivo, url, principal.getUsuario().getId());
	}

	@PutMapping("/{id}")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	@Operation(
			summary = "Editar una entrada del diccionario",
			description = "Reemplaza nombre, sección (descripcion) y descripción (detalle), y en los videos también la url. "
					+ "No cambia la categoría ni el archivo: para subir otra versión se elimina la entrada y se agrega de "
					+ "nuevo. No afecta el estado en la base de conocimientos de la IA.")
	public DiccionarioDocumentoResponse actualizar(
			@PathVariable Long id, @Valid @RequestBody DiccionarioDocumentoUpdateRequest request) {
		return diccionarioDocumentoService.actualizar(id, request);
	}

	@GetMapping("/{id}/download")
	@Operation(summary = "Descargar un documento", description = "Solo para categoria=DOCUMENTO; sobre un VIDEO devuelve 400 (usar la url del listado).")
	public ResponseEntity<byte[]> descargar(@PathVariable Long id) {
		DescargaDiccionario descarga = diccionarioDocumentoService.descargar(id);
		if (descarga.urlFirmada().isPresent()) {
			return ResponseEntity.status(HttpStatus.FOUND)
					.header(HttpHeaders.LOCATION, descarga.urlFirmada().get())
					.build();
		}
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(descarga.tipoMime()))
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + descarga.nombreArchivo() + "\"")
				.body(descarga.contenido());
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	@Operation(summary = "Borrar un documento o video del diccionario")
	public void eliminar(@PathVariable Long id) {
		diccionarioDocumentoService.eliminar(id);
	}

	@GetMapping("/ia/base")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	@Operation(
			summary = "Estado de la base de conocimiento de la IA",
			description = "{documentos, fragmentos, desactualizados, modeloEmbeddings}, según el servicio de IA. "
					+ "desactualizados: fragmentos de otro modelo de embeddings, que la búsqueda ignora hasta reindexar. "
					+ "503 si el servicio de IA no está disponible.")
	public EstadoBaseIa estadoBaseIa() {
		return diccionarioIaService.estadoBase();
	}

	@GetMapping("/ia/usos")
	@Operation(
			summary = "Usos de la IA",
			description = "El catálogo de las sugerencias de la IA a las que se puede limitar un documento (V60): "
					+ "[{codigo, etiqueta}]. Cualquier usuario autenticado: el listado muestra a qué se limita cada uno.")
	public List<UsoIaResponse> usosIa() {
		return diccionarioDocumentoService.usosIa();
	}

	@PutMapping("/{id}/ia/usos")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	@Operation(
			summary = "Limitar un documento a algunos usos de la IA",
			description = "Body {usos: [códigos de /ia/usos]}. Vacío = la IA lo consulta en todas las sugerencias, "
					+ "también las que se agreguen; elegir todos los usos equivale a vacío. 400 con un código que no "
					+ "existe. No reindexa nada: la búsqueda deja afuera los documentos limitados a otros usos.")
	public DiccionarioDocumentoResponse cambiarUsosIa(@PathVariable Long id, @Valid @RequestBody UsosIaRequest request) {
		return diccionarioDocumentoService.cambiarUsosIa(id, request.usos());
	}

	@PostMapping("/{id}/ia")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	@Operation(
			summary = "Incorporar un documento a la base de conocimiento de la IA",
			description = "Solo documentos PDF o Word .docx (admiteIa=true en el listado). Envía el archivo al servicio de IA, "
					+ "que lo fragmenta e indexa, y responde cuando termina: puede tardar minutos. Si ya estaba incorporado, "
					+ "lo reindexa. 400 si el formato no se admite o el servicio rechaza el documento; 503 si el servicio de "
					+ "IA no está disponible (el documento queda en estadoIa=ERROR).")
	public DiccionarioDocumentoResponse incorporarAIa(@PathVariable Long id) {
		return diccionarioIaService.incorporar(id);
	}

	@DeleteMapping("/{id}/ia")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	@Operation(
			summary = "Retirar un documento de la base de conocimiento de la IA",
			description = "Pide al servicio de IA que borre sus fragmentos y deja estadoIa en null. Sobre un documento que "
					+ "no estaba incorporado no hace nada. 503 si el servicio de IA no está disponible (el documento sigue "
					+ "incorporado).")
	public DiccionarioDocumentoResponse retirarDeIa(@PathVariable Long id) {
		return diccionarioIaService.retirar(id);
	}
}
