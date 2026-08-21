package bo.edu.ucb.saducb.modules.notificacion.controller;

import bo.edu.ucb.saducb.modules.notificacion.dto.NotificacionResponse;
import bo.edu.ucb.saducb.modules.notificacion.service.NotificacionService;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notificaciones")
@Tag(name = "Notificaciones", description = "Notificaciones propias del usuario autenticado")
@SecurityRequirement(name = "bearerAuth")
public class NotificacionController {

	private final NotificacionService notificacionService;

	public NotificacionController(NotificacionService notificacionService) {
		this.notificacionService = notificacionService;
	}

	@GetMapping
	@Operation(summary = "Listar mis notificaciones", description = "Paginado, autoscoped al usuario del token.")
	public PagedModel<NotificacionResponse> listar(
			Pageable pageable, @AuthenticationPrincipal CustomUserDetails principal) {
		return new PagedModel<>(notificacionService.listarPropias(principal.getUsuario().getId(), pageable));
	}

	@PatchMapping("/{id}/leer")
	@Operation(summary = "Marcar una notificación como leída", description = "Solo si la notificación pertenece al usuario autenticado.")
	public void marcarLeida(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
		notificacionService.marcarLeida(id, principal.getUsuario().getId());
	}
}
