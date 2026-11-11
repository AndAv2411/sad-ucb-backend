package bo.edu.ucb.saducb.modules.riesgo.controller;

import bo.edu.ucb.saducb.modules.riesgo.dto.EvaluacionFraudeRequest;
import bo.edu.ucb.saducb.modules.riesgo.dto.EvaluacionFraudeResponse;
import bo.edu.ucb.saducb.modules.riesgo.service.EvaluacionFraudeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/fases/{id}/fraude")
@Tag(name = "Factores de riesgo de fraude", description = "Fase 4.3: factores de la NIA 240 (V72)")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
public class EvaluacionFraudeController {

	private final EvaluacionFraudeService service;

	public EvaluacionFraudeController(EvaluacionFraudeService service) {
		this.service = service;
	}

	@GetMapping
	@Operation(
			summary = "Ver la evaluación de los factores de riesgo de fraude (4.3)",
			description = "El catálogo completo de factores, con lo respondido; respuesta y versión en null si no se guardó.")
	public EvaluacionFraudeResponse obtener(@PathVariable Long id) {
		return service.obtener(id);
	}

	@PutMapping
	@Operation(
			summary = "Guardar la evaluación de los factores de riesgo de fraude",
			description = "Reemplaza las respuestas y la conclusión. 400 si la sub-fase no es la 4.3 o un factor no existe; "
					+ "409 si la versión no coincide o la sub-fase ya fue revisada.")
	public EvaluacionFraudeResponse guardar(@PathVariable Long id, @Valid @RequestBody EvaluacionFraudeRequest request) {
		return service.guardar(id, request);
	}
}
