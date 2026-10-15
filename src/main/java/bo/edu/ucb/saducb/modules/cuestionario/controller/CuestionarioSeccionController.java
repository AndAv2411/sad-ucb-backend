package bo.edu.ucb.saducb.modules.cuestionario.controller;

import bo.edu.ucb.saducb.modules.cuestionario.dto.OrdenCuestionarioRequest;
import bo.edu.ucb.saducb.modules.cuestionario.dto.SeccionCuestionarioRequest;
import bo.edu.ucb.saducb.modules.cuestionario.dto.SeccionCuestionarioResponse;
import bo.edu.ucb.saducb.modules.cuestionario.service.CuestionarioSeccionService;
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
		name = "Cuestionario de control interno",
		description = "Preguntas de la 3.1 por ciclo, que revisores y socio aprueban o rechazan con motivo (V48)")
@SecurityRequirement(name = "bearerAuth")
public class CuestionarioSeccionController {

	private final CuestionarioSeccionService seccionService;

	public CuestionarioSeccionController(CuestionarioSeccionService seccionService) {
		this.seccionService = seccionService;
	}

	@GetMapping("/api/v1/fases/{id}/secciones-cuestionario")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(summary = "Listar las secciones del cuestionario de la 3.1, en orden (V61)")
	public List<SeccionCuestionarioResponse> listar(@PathVariable Long id) {
		return seccionService.listar(id);
	}

	@PostMapping("/api/v1/fases/{id}/secciones-cuestionario")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(
			summary = "Crear una sección en un ciclo (V61)",
			description = "Body {cicloId (null: sin ciclo), nombre}. Queda al final. 400 si el nombre ya existe en el ciclo "
					+ "(sin mirar mayúsculas ni tildes); 409 con la 3.1 revisada o aprobada.")
	public SeccionCuestionarioResponse crear(@PathVariable Long id, @Valid @RequestBody SeccionCuestionarioRequest request) {
		return seccionService.crear(id, request);
	}

	@PutMapping("/api/v1/secciones-cuestionario/{id}")
	@PreAuthorize("@proyectoSecurity.esMiembroDeSeccion(#id, authentication)")
	@Operation(summary = "Renombrar una sección", description = "Body {nombre, version}. El ciclo no cambia.")
	public SeccionCuestionarioResponse renombrar(
			@PathVariable Long id, @Valid @RequestBody SeccionCuestionarioRequest request) {
		return seccionService.renombrar(id, request);
	}

	@DeleteMapping("/api/v1/secciones-cuestionario/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("@proyectoSecurity.esMiembroDeSeccion(#id, authentication)")
	@Operation(summary = "Eliminar una sección", description = "Sus preguntas quedan sin sección, con su revisión.")
	public void eliminar(@PathVariable Long id) {
		seccionService.eliminar(id);
	}

	@PutMapping("/api/v1/fases/{id}/preguntas-cuestionario/orden")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(
			summary = "Reordenar un ciclo del cuestionario (V61)",
			description = "Body {cicloId, secciones: [ids en orden], preguntas: [{id, seccionId}] en orden}: todo lo del "
					+ "ciclo, ni más ni menos (409 «Orden desactualizado» si no). No cambia el estado ni la versión de las "
					+ "preguntas. 409 con la 3.1 revisada o aprobada.")
	public void ordenar(@PathVariable Long id, @Valid @RequestBody OrdenCuestionarioRequest request) {
		seccionService.ordenar(id, request);
	}
}
