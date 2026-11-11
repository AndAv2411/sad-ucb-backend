package bo.edu.ucb.saducb.modules.evaluacion.controller;

import bo.edu.ucb.saducb.modules.evaluacion.dto.EvaluacionRequest;
import bo.edu.ucb.saducb.modules.evaluacion.dto.EvaluacionResponse;
import bo.edu.ucb.saducb.modules.evaluacion.service.EvaluacionService;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/proyectos/{id}/evaluaciones")
@Tag(name = "Evaluación académica", description = "Nota del revisor sobre un miembro del proyecto: rúbrica de cuatro criterios de 0 a 25 (V73)")
@SecurityRequirement(name = "bearerAuth")
public class EvaluacionController {

	private final EvaluacionService evaluacionService;

	public EvaluacionController(EvaluacionService evaluacionService) {
		this.evaluacionService = evaluacionService;
	}

	@GetMapping
	@PreAuthorize("@proyectoSecurity.esDireccion(#id, authentication)")
	@Operation(
			summary = "Listar las evaluaciones del proyecto",
			description = "Solo un revisor (GERENTE/SUPERVISOR) — son notas del equipo, no algo que un miembro deba ver de sus compañeros.")
	public List<EvaluacionResponse> listar(@PathVariable Long id) {
		return evaluacionService.listar(id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("@proyectoSecurity.esDireccion(#id, authentication)")
	@Operation(
			summary = "Calificar a un miembro del proyecto",
			description = "Solo un revisor (GERENTE/SUPERVISOR). Con la rúbrica (puntajes), la nota es la suma de los cuatro criterios. Volver a calificar al mismo usuario actualiza la nota existente (upsert por proyecto+usuario).")
	public EvaluacionResponse calificar(
			@PathVariable Long id, @Valid @RequestBody EvaluacionRequest request, @AuthenticationPrincipal CustomUserDetails principal) {
		return evaluacionService.calificar(id, request, principal.getUsuario().getId());
	}
}
