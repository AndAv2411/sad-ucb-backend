package bo.edu.ucb.saducb.modules.hallazgo.controller;

import bo.edu.ucb.saducb.modules.hallazgo.dto.HallazgoRequest;
import bo.edu.ucb.saducb.modules.hallazgo.dto.HallazgoResponse;
import bo.edu.ucb.saducb.modules.hallazgo.service.HallazgoService;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Hallazgos", description = "Hallazgos de auditoría del proyecto (condición/criterio/causa/efecto/recomendación)")
@SecurityRequirement(name = "bearerAuth")
public class HallazgoController {

	private final HallazgoService hallazgoService;

	public HallazgoController(HallazgoService hallazgoService) {
		this.hallazgoService = hallazgoService;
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
	@Operation(summary = "Editar un hallazgo")
	public HallazgoResponse actualizar(@PathVariable Long id, @Valid @RequestBody HallazgoRequest request) {
		return hallazgoService.actualizar(id, request);
	}

	@DeleteMapping("/api/v1/hallazgos/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("@proyectoSecurity.esMiembroDeHallazgo(#id, authentication)")
	@Operation(summary = "Borrar un hallazgo")
	public void eliminar(@PathVariable Long id) {
		hallazgoService.eliminar(id);
	}
}
