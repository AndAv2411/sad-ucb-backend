package bo.edu.ucb.saducb.modules.fase.controller;

import bo.edu.ucb.saducb.modules.fase.dto.ApartadoCompletoResponse;
import bo.edu.ucb.saducb.modules.fase.dto.MarcarApartadoRequest;
import bo.edu.ucb.saducb.modules.fase.service.ApartadoCompletoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/fases/{id}/apartados")
@Tag(
		name = "Apartados de las fichas",
		description = "Marcas de «Completo» de los apartados de las fichas de texto (1.1, 1.2 y 2.1), V46")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
public class ApartadoController {

	private final ApartadoCompletoService apartadoCompletoService;

	public ApartadoController(ApartadoCompletoService apartadoCompletoService) {
		this.apartadoCompletoService = apartadoCompletoService;
	}

	@GetMapping
	@Operation(summary = "Ver qué apartados están marcados como completos, por quién y cuándo")
	public List<ApartadoCompletoResponse> listar(@PathVariable Long id) {
		return apartadoCompletoService.listar(id);
	}

	@PutMapping("/{clave}")
	@Operation(
			summary = "Marcar un apartado como completo",
			description = "Lo marca quien hace la petición. Volver a marcarlo reemplaza la marca (con la huella nueva). "
					+ "409 si la sub-fase está revisada o aprobada; 400 si la sub-fase no tiene ese apartado.")
	public ApartadoCompletoResponse marcar(
			@PathVariable Long id, @PathVariable String clave, @Valid @RequestBody MarcarApartadoRequest request) {
		return apartadoCompletoService.marcar(id, clave, request.huella());
	}

	@DeleteMapping("/{clave}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Quitar la marca de completo de un apartado", description = "No falla si no estaba marcado.")
	public void desmarcar(@PathVariable Long id, @PathVariable String clave) {
		apartadoCompletoService.desmarcar(id, clave);
	}
}
