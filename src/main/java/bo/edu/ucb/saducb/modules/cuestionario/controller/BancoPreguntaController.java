package bo.edu.ucb.saducb.modules.cuestionario.controller;

import bo.edu.ucb.saducb.modules.cuestionario.dto.BancoPreguntaLoteRequest;
import bo.edu.ucb.saducb.modules.cuestionario.dto.BancoPreguntaRequest;
import bo.edu.ucb.saducb.modules.cuestionario.dto.BancoPreguntaResponse;
import bo.edu.ucb.saducb.modules.cuestionario.dto.LoteBancoResponse;
import bo.edu.ucb.saducb.modules.cuestionario.service.BancoPreguntaService;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/banco-preguntas")
@Tag(name = "Banco de preguntas", description = "Preguntas de control interno para la 3.1, que mantiene el administrador (V57)")
@SecurityRequirement(name = "bearerAuth")
public class BancoPreguntaController {

	private final BancoPreguntaService bancoPreguntaService;

	public BancoPreguntaController(BancoPreguntaService bancoPreguntaService) {
		this.bancoPreguntaService = bancoPreguntaService;
	}

	@GetMapping
	@Operation(summary = "Listar el banco", description = "Cualquier usuario: los miembros lo usan en la 3.1. Por categoría y en el orden en que se cargaron.")
	public List<BancoPreguntaResponse> listar() {
		return bancoPreguntaService.listar();
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	@Operation(summary = "Agregar una pregunta al banco", description = "Body {categoria (≤200), texto (≤5000)}. 400 en texto si ya está en esa categoría.")
	public BancoPreguntaResponse crear(
			@Valid @RequestBody BancoPreguntaRequest request, @AuthenticationPrincipal CustomUserDetails principal) {
		return bancoPreguntaService.crear(request, principal.getUsuario().getId());
	}

	@PostMapping("/lote")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	@Operation(summary = "Agregar varias preguntas", description = "Body {preguntas: [{categoria, texto}]} (hasta 500). Las repetidas se saltan y se cuentan en omitidas.")
	public LoteBancoResponse crearLote(
			@Valid @RequestBody BancoPreguntaLoteRequest request, @AuthenticationPrincipal CustomUserDetails principal) {
		return bancoPreguntaService.crearLote(request, principal.getUsuario().getId());
	}

	@PutMapping("/{id}")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	@Operation(summary = "Editar una pregunta del banco", description = "Con version: 409 si otro la editó. Las copias ya agregadas a proyectos no cambian.")
	public BancoPreguntaResponse actualizar(@PathVariable Long id, @Valid @RequestBody BancoPreguntaRequest request) {
		return bancoPreguntaService.actualizar(id, request);
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	@Operation(summary = "Borrar una pregunta del banco", description = "Las copias ya agregadas a proyectos se quedan.")
	public void eliminar(@PathVariable Long id) {
		bancoPreguntaService.eliminar(id);
	}
}
