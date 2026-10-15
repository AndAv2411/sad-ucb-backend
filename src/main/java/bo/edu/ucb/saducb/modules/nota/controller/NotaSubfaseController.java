package bo.edu.ucb.saducb.modules.nota.controller;

import bo.edu.ucb.saducb.modules.nota.dto.CambioDeNotaRequest;
import bo.edu.ucb.saducb.modules.nota.dto.NotaRequest;
import bo.edu.ucb.saducb.modules.nota.dto.NotaResponse;
import bo.edu.ucb.saducb.modules.nota.service.NotaSubfaseService;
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

/**
 * Notas y tareas por sub-fase (V49). Las que cuelgan de una nota (`/notas/{id}`) no llevan {@code @PreAuthorize}: el
 * servicio solo deja verla, tocarla o marcarla a quien la escribió o la recibe, y a cualquier otro le responde 404.
 */
@RestController
@Tag(name = "Notas y pendientes", description = "Notas por sub-fase entre miembros del equipo, o para uno mismo (V49)")
@SecurityRequirement(name = "bearerAuth")
public class NotaSubfaseController {

	private final NotaSubfaseService notaService;

	public NotaSubfaseController(NotaSubfaseService notaService) {
		this.notaService = notaService;
	}

	@GetMapping("/api/v1/fases/{id}/notas")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(
			summary = "Las notas de la sub-fase que escribí o recibí",
			description = "Nunca las de otros: ni el resto del equipo ni el administrador las ven. De la más nueva a la más vieja.")
	public List<NotaResponse> listar(@PathVariable Long id) {
		return notaService.listar(id);
	}

	@PostMapping("/api/v1/fases/{id}/notas")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(
			summary = "Escribir una nota para un miembro del proyecto o para uno mismo",
			description = "Body {destinatarioId, texto, fechaLimite?}. 400 si el destinatario no es del proyecto. Se puede "
					+ "también con la sub-fase revisada o aprobada, y no la cambia. Avisa a quien la recibe.")
	public NotaResponse crear(@PathVariable Long id, @Valid @RequestBody NotaRequest request) {
		return notaService.crear(id, request);
	}

	@PutMapping("/api/v1/notas/{id}")
	@Operation(
			summary = "Editar el texto o la fecha límite (solo quien la escribió)",
			description = "Body {texto, fechaLimite?, version}. 403 si la recibió y no la escribió; 404 si no es suya.")
	public NotaResponse actualizar(@PathVariable Long id, @Valid @RequestBody NotaRequest request) {
		return notaService.actualizar(id, request);
	}

	@DeleteMapping("/api/v1/notas/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Borrar una nota (solo quien la escribió)")
	public void eliminar(@PathVariable Long id) {
		notaService.eliminar(id);
	}

	@PostMapping("/api/v1/notas/{id}/lista")
	@Operation(
			summary = "Marcarla como lista (solo quien la recibió)",
			description = "Avisa a quien la escribió, si no es la misma persona.")
	public NotaResponse marcarLista(@PathVariable Long id) {
		return notaService.marcarLista(id, true);
	}

	@DeleteMapping("/api/v1/notas/{id}/lista")
	@Operation(summary = "Reabrirla (solo quien la recibió)")
	public NotaResponse reabrir(@PathVariable Long id) {
		return notaService.marcarLista(id, false);
	}

	@PostMapping("/api/v1/notas/{id}/devolver")
	@Operation(
			summary = "Devolver un pendiente marcado como listo (solo quien la escribió)",
			description = "Body {motivo, destinatarioId?, version}. Vuelve a «Pendiente»; el motivo es obligatorio. Con "
					+ "destinatarioId distinto, además la pasa a esa persona. 400 si no estaba lista o es una nota personal.")
	public NotaResponse devolver(@PathVariable Long id, @Valid @RequestBody CambioDeNotaRequest request) {
		return notaService.devolver(id, request);
	}

	@PostMapping("/api/v1/notas/{id}/reasignar")
	@Operation(
			summary = "Reasignar un pendiente a otro miembro (solo quien la escribió)",
			description = "Body {destinatarioId, motivo?, version}. Vuelve a «Pendiente» para la persona nueva; la anterior "
					+ "deja de verla. Avisa a las dos.")
	public NotaResponse reasignar(@PathVariable Long id, @Valid @RequestBody CambioDeNotaRequest request) {
		return notaService.reasignar(id, request);
	}

	@GetMapping("/api/v1/notas/mias")
	@Operation(
			summary = "Mis pendientes: las notas abiertas que recibí, en todos mis proyectos",
			description = "Con el proyecto y la sub-fase de cada una. Primero las que tienen fecha límite, la más cercana arriba.")
	public List<NotaResponse> misTareas() {
		return notaService.misTareas();
	}
}
