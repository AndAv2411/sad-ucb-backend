package bo.edu.ucb.saducb.modules.invitacion.controller;

import bo.edu.ucb.saducb.modules.invitacion.dto.InvitacionRequest;
import bo.edu.ucb.saducb.modules.invitacion.dto.InvitacionResponse;
import bo.edu.ucb.saducb.modules.invitacion.service.InvitacionService;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Invitaciones", description = "Invitar miembros a un proyecto por email, con aceptar/rechazar")
@SecurityRequirement(name = "bearerAuth")
public class InvitacionController {

	private final InvitacionService invitacionService;

	public InvitacionController(InvitacionService invitacionService) {
		this.invitacionService = invitacionService;
	}

	@PostMapping("/api/v1/proyectos/{id}/invitaciones")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("@proyectoSecurity.esMiembro(#id, authentication)")
	@Operation(
			summary = "Invitar a alguien a un proyecto",
			description = "Por email, no por usuarioId. Queda PENDIENTE hasta que el invitado la acepte o rechace.")
	public InvitacionResponse crear(
			@PathVariable Long id, @Valid @RequestBody InvitacionRequest request, @AuthenticationPrincipal CustomUserDetails principal) {
		return invitacionService.crear(id, request, principal.getUsuario().getId());
	}

	@GetMapping("/api/v1/proyectos/{id}/invitaciones")
	@PreAuthorize("@proyectoSecurity.esMiembro(#id, authentication)")
	@Operation(summary = "Listar las invitaciones de un proyecto", description = "Todos los estados, más reciente primero.")
	public List<InvitacionResponse> listarPorProyecto(@PathVariable Long id) {
		return invitacionService.listarPorProyecto(id);
	}

	@GetMapping("/api/v1/invitaciones")
	@Operation(summary = "Ver mis invitaciones pendientes", description = "Autoscoped al usuario del token, solo las PENDIENTE.")
	public List<InvitacionResponse> listarPropias(@AuthenticationPrincipal CustomUserDetails principal) {
		return invitacionService.listarPropiasPendientes(principal.getUsuario().getId());
	}

	@DeleteMapping("/api/v1/invitaciones/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("@proyectoSecurity.esMiembroDeInvitacion(#id, authentication)")
	@Operation(
			summary = "Cancelar una invitación pendiente",
			description = "Cualquier miembro del proyecto que la mandó (no solo quien la envió) — mismo nivel de "
					+ "permiso que crearla. Solo aplica sobre invitaciones PENDIENTE; 409 si ya fue aceptada o rechazada.")
	public void cancelar(@PathVariable Long id) {
		invitacionService.cancelar(id);
	}

	@PostMapping("/api/v1/invitaciones/{id}/aceptar")
	@PreAuthorize("@proyectoSecurity.esInvitado(#id, authentication)")
	@Operation(summary = "Aceptar una invitación", description = "Solo el invitado. Crea el ProyectoMiembro con el rol propuesto.")
	public InvitacionResponse aceptar(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
		return invitacionService.aceptar(id, principal.getUsuario().getId());
	}

	@PostMapping("/api/v1/invitaciones/{id}/rechazar")
	@PreAuthorize("@proyectoSecurity.esInvitado(#id, authentication)")
	@Operation(summary = "Rechazar una invitación", description = "Solo el invitado. No crea membresía.")
	public InvitacionResponse rechazar(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
		return invitacionService.rechazar(id, principal.getUsuario().getId());
	}
}
