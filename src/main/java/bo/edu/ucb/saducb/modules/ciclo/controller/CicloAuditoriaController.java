package bo.edu.ucb.saducb.modules.ciclo.controller;

import bo.edu.ucb.saducb.modules.ciclo.dto.CicloAuditoriaRequest;
import bo.edu.ucb.saducb.modules.ciclo.dto.CicloAuditoriaResponse;
import bo.edu.ucb.saducb.modules.ciclo.service.CicloAuditoriaService;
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
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(
		name = "Ciclos de auditoría",
		description = "Catálogo de ciclos por proyecto, para emparejar evidencia (cuestionarios, flujogramas, etc.) del mismo ciclo")
@SecurityRequirement(name = "bearerAuth")
public class CicloAuditoriaController {

	private final CicloAuditoriaService cicloAuditoriaService;

	public CicloAuditoriaController(CicloAuditoriaService cicloAuditoriaService) {
		this.cicloAuditoriaService = cicloAuditoriaService;
	}

	@GetMapping("/api/v1/proyectos/{id}/ciclos")
	@PreAuthorize("@proyectoSecurity.esMiembro(#id, authentication)")
	@Operation(summary = "Listar los ciclos de auditoría de un proyecto")
	public List<CicloAuditoriaResponse> listar(@PathVariable Long id) {
		return cicloAuditoriaService.listar(id);
	}

	@PostMapping("/api/v1/proyectos/{id}/ciclos")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("@proyectoSecurity.esMiembro(#id, authentication)")
	@Operation(summary = "Crear un ciclo de auditoría")
	public CicloAuditoriaResponse crear(@PathVariable Long id, @Valid @RequestBody CicloAuditoriaRequest request) {
		return cicloAuditoriaService.crear(id, request);
	}

	@PutMapping("/api/v1/ciclos/{id}")
	@PreAuthorize("@proyectoSecurity.esMiembroDeCiclo(#id, authentication)")
	@Operation(summary = "Editar un ciclo de auditoría")
	public CicloAuditoriaResponse actualizar(@PathVariable Long id, @Valid @RequestBody CicloAuditoriaRequest request) {
		return cicloAuditoriaService.actualizar(id, request);
	}

	@DeleteMapping("/api/v1/ciclos/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("@proyectoSecurity.esMiembroDeCiclo(#id, authentication)")
	@Operation(summary = "Borrar un ciclo de auditoría", description = "No borra la evidencia asociada, solo la desetiqueta (ciclo_id queda null).")
	public void eliminar(@PathVariable Long id) {
		cicloAuditoriaService.eliminar(id);
	}
}
