package bo.edu.ucb.saducb.modules.riesgo.controller;

import bo.edu.ucb.saducb.modules.riesgo.dto.MaterialidadRequest;
import bo.edu.ucb.saducb.modules.riesgo.dto.MaterialidadResponse;
import bo.edu.ucb.saducb.modules.riesgo.service.MaterialidadService;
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
@RequestMapping("/api/v1/fases/{id}")
@Tag(name = "Materialidad", description = "Fase 4.1: cálculo de materialidad")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
public class MaterialidadController {

	private final MaterialidadService materialidadService;

	public MaterialidadController(MaterialidadService materialidadService) {
		this.materialidadService = materialidadService;
	}

	@GetMapping("/materialidad")
	@Operation(summary = "Ver el cálculo de materialidad (fase 4.1)", description = "200 con campos en null si todavía no se llenó.")
	public MaterialidadResponse obtener(@PathVariable Long id) {
		return materialidadService.obtener(id);
	}

	@PutMapping("/materialidad")
	@Operation(
			summary = "Guardar el cálculo de materialidad",
			description = "Calcula materialidad global y de desempeño; los campos de redondeo son criterio del auditor.")
	public MaterialidadResponse guardar(@PathVariable Long id, @Valid @RequestBody MaterialidadRequest request) {
		return materialidadService.actualizar(id, request);
	}
}
