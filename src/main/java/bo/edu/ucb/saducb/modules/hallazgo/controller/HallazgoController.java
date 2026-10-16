package bo.edu.ucb.saducb.modules.hallazgo.controller;

import bo.edu.ucb.saducb.modules.hallazgo.dto.ArchivoHallazgoResponse;
import bo.edu.ucb.saducb.modules.hallazgo.dto.HallazgoRequest;
import bo.edu.ucb.saducb.modules.hallazgo.dto.HallazgoResponse;
import bo.edu.ucb.saducb.modules.hallazgo.dto.RevisarHallazgoRequest;
import bo.edu.ucb.saducb.modules.hallazgo.dto.VincularArchivoRequest;
import bo.edu.ucb.saducb.modules.hallazgo.service.HallazgoArchivoService;
import bo.edu.ucb.saducb.modules.hallazgo.service.HallazgoService;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Tag(name = "Hallazgos", description = "Hallazgos de auditoría del proyecto (condición/criterio/causa/efecto/recomendación)")
@SecurityRequirement(name = "bearerAuth")
public class HallazgoController {

	private final HallazgoService hallazgoService;
	private final HallazgoArchivoService archivoService;

	public HallazgoController(HallazgoService hallazgoService, HallazgoArchivoService archivoService) {
		this.hallazgoService = hallazgoService;
		this.archivoService = archivoService;
	}

	@GetMapping("/api/v1/proyectos/{id}/hallazgos")
	@PreAuthorize("@proyectoSecurity.esMiembro(#id, authentication)")
	@Operation(summary = "Listar los hallazgos de un proyecto")
	public List<HallazgoResponse> listar(@PathVariable Long id) {
		return hallazgoService.listar(id);
	}

	@PostMapping("/api/v1/proyectos/{id}/hallazgos")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("@proyectoSecurity.esMiembro(#id, authentication)")
	@Operation(summary = "Crear un hallazgo")
	public HallazgoResponse crear(
			@PathVariable Long id, @Valid @RequestBody HallazgoRequest request, @AuthenticationPrincipal CustomUserDetails principal) {
		return hallazgoService.crear(id, request, principal.getUsuario().getId());
	}

	@PutMapping("/api/v1/hallazgos/{id}")
	@PreAuthorize("@proyectoSecurity.esMiembroDeHallazgo(#id, authentication)")
	@Operation(
			summary = "Editar un hallazgo",
			description = "Body con {version} (opcional; con otra, 409). Uno rechazado no se edita (409 «Hallazgo "
					+ "rechazado»); editar el texto de uno aceptado lo vuelve a pendiente.")
	public HallazgoResponse actualizar(@PathVariable Long id, @Valid @RequestBody HallazgoRequest request) {
		return hallazgoService.actualizar(id, request);
	}

	@PostMapping("/api/v1/hallazgos/{id}/aceptar")
	@PreAuthorize("@proyectoSecurity.puedeRevisarHallazgo(#id, authentication)")
	@Operation(
			summary = "Aceptar un hallazgo (V64)",
			description = "Gerente, supervisor o socio. Body {version}; con otra versión, 409 «Conflicto de edición». "
					+ "También desde rechazado.")
	public HallazgoResponse aceptar(@PathVariable Long id, @Valid @RequestBody RevisarHallazgoRequest request) {
		return hallazgoService.aceptar(id, request);
	}

	@PostMapping("/api/v1/hallazgos/{id}/rechazar")
	@PreAuthorize("@proyectoSecurity.puedeRevisarHallazgo(#id, authentication)")
	@Operation(
			summary = "Rechazar un hallazgo, con motivo (V64)",
			description = "Body {motivo, version}; sin motivo, 400. Queda como registro: ya no se edita ni se borra. Le "
					+ "llega un aviso a quien lo escribió.")
	public HallazgoResponse rechazar(@PathVariable Long id, @Valid @RequestBody RevisarHallazgoRequest request) {
		return hallazgoService.rechazar(id, request);
	}

	@PostMapping(value = "/api/v1/hallazgos/{id}/archivos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("@proyectoSecurity.esMiembroDeHallazgo(#id, authentication)")
	@Operation(
			summary = "Subir un archivo a un hallazgo (V65)",
			description = "Multipart con «archivo» (las mismas reglas de tamaño y tipo que las evidencias). Devuelve los "
					+ "archivos del hallazgo. 409 «Hallazgo rechazado» si está rechazado.")
	public List<ArchivoHallazgoResponse> subirArchivo(@PathVariable Long id, @RequestParam("archivo") MultipartFile archivo) {
		return archivoService.subir(id, archivo);
	}

	@PostMapping("/api/v1/hallazgos/{id}/vinculos")
	@PreAuthorize("@proyectoSecurity.esMiembroDeHallazgo(#id, authentication)")
	@Operation(
			summary = "Vincular a un hallazgo un archivo de una sub-fase (V65)",
			description = "Body {evidenciaId}: un archivo vigente del mismo proyecto (400 si es de otro proyecto o de otro "
					+ "hallazgo). Sigue siendo de su sub-fase; se muestra su versión vigente. Vincularlo dos veces no lo repite.")
	public List<ArchivoHallazgoResponse> vincular(@PathVariable Long id, @Valid @RequestBody VincularArchivoRequest request) {
		return archivoService.vincular(id, request.evidenciaId());
	}

	@DeleteMapping("/api/v1/hallazgos/{id}/archivos/{evidenciaId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("@proyectoSecurity.esMiembroDeHallazgo(#id, authentication)")
	@Operation(
			summary = "Quitar un archivo de un hallazgo (V65)",
			description = "Cualquier miembro. Uno subido al hallazgo se borra; uno vinculado solo se desvincula y sigue en "
					+ "su sub-fase. 409 si el hallazgo está rechazado.")
	public void quitarArchivo(@PathVariable Long id, @PathVariable Long evidenciaId) {
		archivoService.quitar(id, evidenciaId);
	}

	@DeleteMapping("/api/v1/hallazgos/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("@proyectoSecurity.esMiembroDeHallazgo(#id, authentication)")
	@Operation(summary = "Borrar un hallazgo", description = "Uno rechazado no se borra: 409 «Hallazgo rechazado».")
	public void eliminar(@PathVariable Long id) {
		hallazgoService.eliminar(id);
	}
}
