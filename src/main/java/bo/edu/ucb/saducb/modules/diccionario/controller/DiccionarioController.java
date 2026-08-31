package bo.edu.ucb.saducb.modules.diccionario.controller;

import bo.edu.ucb.saducb.modules.diccionario.dto.DiccionarioDocumentoResponse;
import bo.edu.ucb.saducb.modules.diccionario.entity.CategoriaDiccionario;
import bo.edu.ucb.saducb.modules.diccionario.service.DescargaDiccionario;
import bo.edu.ucb.saducb.modules.diccionario.service.DiccionarioDocumentoService;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/diccionario")
@Tag(name = "Diccionario", description = "Biblioteca de documentos y videos (plantillas, normativa, guías, tutoriales)")
@SecurityRequirement(name = "bearerAuth")
public class DiccionarioController {

	private final DiccionarioDocumentoService diccionarioDocumentoService;

	public DiccionarioController(DiccionarioDocumentoService diccionarioDocumentoService) {
		this.diccionarioDocumentoService = diccionarioDocumentoService;
	}

	@GetMapping
	@Operation(summary = "Listar el diccionario", description = "Abierto a cualquier usuario autenticado. Filtro opcional por categoría.")
	public List<DiccionarioDocumentoResponse> listar(@RequestParam(required = false) CategoriaDiccionario categoria) {
		return diccionarioDocumentoService.listar(categoria);
	}

	@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasRole('SUPERADMIN')")
	@Operation(
			summary = "Agregar un documento o video",
			description = "categoria=DOCUMENTO sube un archivo; categoria=VIDEO requiere una url externa (no se sube archivo).")
	public DiccionarioDocumentoResponse subir(
			@RequestParam CategoriaDiccionario categoria,
			@RequestParam String nombre,
			@RequestParam(required = false) String descripcion,
			@RequestParam(required = false) MultipartFile archivo,
			@RequestParam(required = false) String url,
			@AuthenticationPrincipal CustomUserDetails principal) {
		return diccionarioDocumentoService.subir(categoria, nombre, descripcion, archivo, url, principal.getUsuario().getId());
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
	@PreAuthorize("hasRole('SUPERADMIN')")
	@Operation(summary = "Borrar un documento o video del diccionario")
	public void eliminar(@PathVariable Long id) {
		diccionarioDocumentoService.eliminar(id);
	}
}
