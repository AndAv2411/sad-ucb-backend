package bo.edu.ucb.saducb.modules.evidencia.controller;

import bo.edu.ucb.saducb.modules.evidencia.dto.EvidenciaResponse;
import bo.edu.ucb.saducb.modules.evidencia.entity.ContextoEvidencia;
import bo.edu.ucb.saducb.modules.evidencia.service.DescargaEvidencia;
import bo.edu.ucb.saducb.modules.evidencia.service.EvidenciaService;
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
import bo.edu.ucb.saducb.common.exception.CampoInvalidoException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Tag(name = "Evidencias", description = "Archivos de respaldo: subida, listado, descarga y borrado")
@SecurityRequirement(name = "bearerAuth")
public class EvidenciaController {

	private final EvidenciaService evidenciaService;

	public EvidenciaController(EvidenciaService evidenciaService) {
		this.evidenciaService = evidenciaService;
	}

	@PostMapping(value = "/api/v1/evidencias", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#faseId, authentication)")
	@Operation(
			summary = "Subir una evidencia",
			description = "Multipart: archivo + faseId + contexto + cicloId opcional (para emparejar con otra evidencia del mismo ciclo de negocio) + descripcion opcional (hasta 500 caracteres; en blanco se guarda como null).")
	public EvidenciaResponse subir(
			@RequestParam("archivo") MultipartFile archivo,
			@RequestParam Long faseId,
			@RequestParam ContextoEvidencia contexto,
			@RequestParam(required = false) Long cicloId,
			@RequestParam(required = false) String descripcion,
			@AuthenticationPrincipal CustomUserDetails principal) {
		// La población del muestreo y el MPA entran por sus propios endpoints, que los procesan y versionan.
		if (EvidenciaService.SIN_VERSIONES.contains(contexto)) {
			throw new CampoInvalidoException("contexto", "este tipo de archivo se sube desde su propia pantalla");
		}
		return evidenciaService.subir(archivo, faseId, contexto, cicloId, descripcion, principal.getUsuario().getId());
	}

	@GetMapping("/api/v1/proyectos/{id}/evidencias")
	@PreAuthorize("@proyectoSecurity.esMiembro(#id, authentication)")
	@Operation(
			summary = "Listar evidencias de un proyecto",
			description = "Filtros opcionales por contexto, por ciclo de auditoría y por sub-fase (faseId).")
	public List<EvidenciaResponse> listarPorProyecto(
			@PathVariable Long id,
			@RequestParam(required = false) ContextoEvidencia contexto,
			@RequestParam(required = false) Long cicloId,
			@RequestParam(required = false) Long faseId) {
		return evidenciaService.listarPorProyecto(id, contexto, cicloId, faseId);
	}

	@GetMapping("/api/v1/evidencias/{id}/download")
	@PreAuthorize("@proyectoSecurity.esMiembroDeEvidencia(#id, authentication)")
	@Operation(
			summary = "Descargar una evidencia",
			description = "Con GCS activo devuelve una URL firmada; en local transmite el archivo directamente.")
	public ResponseEntity<byte[]> descargar(@PathVariable Long id) {
		DescargaEvidencia descarga = evidenciaService.descargar(id);
		if (descarga.urlFirmada().isPresent()) {
			return ResponseEntity.status(HttpStatus.FOUND)
					.header(HttpHeaders.LOCATION, descarga.urlFirmada().get())
					.build();
		}
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(descarga.tipoMime() != null ? descarga.tipoMime() : "application/octet-stream"))
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + descarga.nombreArchivo() + "\"")
				.body(descarga.contenido());
	}

	@PostMapping(value = "/api/v1/evidencias/{id}/versiones", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("@proyectoSecurity.esMiembroDeEvidencia(#id, authentication)")
	@Operation(
			summary = "Subir una versión nueva de una evidencia",
			description = "V38 (auditoría, 2026-09-30). Cualquier miembro del proyecto, aunque el archivo lo haya subido "
					+ "otro. Multipart: archivo + descripcion opcional (sin ella se conserva la de la versión anterior). "
					+ "La nueva hereda sub-fase, contexto y ciclo, y reemplaza a la vigente, que sale del listado pero "
					+ "queda en GET /evidencias/{id}/versiones. 409 «Versión no disponible» si la evidencia ya fue "
					+ "reemplazada o no admite versiones (población del muestreo, MPA); 409 si la fase está revisada o "
					+ "aprobada. Avisa a quien subió la anterior y queda en la bitácora (EVIDENCIA_NUEVA_VERSION).")
	public EvidenciaResponse subirNuevaVersion(
			@PathVariable Long id,
			@RequestParam("archivo") MultipartFile archivo,
			@RequestParam(required = false) String descripcion,
			@AuthenticationPrincipal CustomUserDetails principal) {
		return evidenciaService.subirNuevaVersion(id, archivo, descripcion, principal.getUsuario().getId());
	}

	@GetMapping("/api/v1/evidencias/{id}/versiones")
	@PreAuthorize("@proyectoSecurity.esMiembroDeEvidencia(#id, authentication)")
	@Operation(
			summary = "Historial de versiones de una evidencia",
			description = "De la vigente a la original, sin las borradas. Cada una se descarga con su propio id.")
	public List<EvidenciaResponse> versiones(@PathVariable Long id) {
		return evidenciaService.versiones(id);
	}

	@DeleteMapping("/api/v1/evidencias/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("@proyectoSecurity.esMiembroDeEvidencia(#id, authentication) "
			+ "and @proyectoSecurity.esAutorDeEvidencia(#id, authentication)")
	@Operation(
			summary = "Borrar una evidencia",
			description = "Solo quien la subió puede borrarla — 403 para cualquier otro miembro del proyecto, "
					+ "incluido un revisor. Es borrado lógico: la fila y el archivo original se conservan, la "
					+ "evidencia solo deja de aparecer en el listado y de poder descargarse. Con versiones (V38) se "
					+ "borra la vigente y la anterior vuelve a serlo; borrar una ya reemplazada da 409.")
	public void eliminar(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
		// El 204 no lleva cuerpo: se descarta a propósito lo que devuelve el servicio (EvidenciaResponse), que
		// existe solo para que @Auditable pueda registrar el proyectoId — ver el javadoc de eliminar().
		evidenciaService.eliminar(id, principal.getUsuario().getId());
	}
}
