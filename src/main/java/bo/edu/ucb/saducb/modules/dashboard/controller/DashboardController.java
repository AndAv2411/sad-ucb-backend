package bo.edu.ucb.saducb.modules.dashboard.controller;

import bo.edu.ucb.saducb.modules.dashboard.dto.DashboardResponse;
import bo.edu.ucb.saducb.modules.dashboard.service.DashboardService;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
@Tag(name = "Dashboard", description = "Resumen agregado para la pantalla principal del usuario autenticado")
@SecurityRequirement(name = "bearerAuth")
public class DashboardController {

	private final DashboardService dashboardService;

	public DashboardController(DashboardService dashboardService) {
		this.dashboardService = dashboardService;
	}

	@GetMapping
	@Operation(
			summary = "Dashboard del usuario autenticado",
			description = "Proyectos recientes (donde el usuario es miembro), contadores por estado y "
					+ "notificaciones no leídas. Siempre autoscoped al usuario del token, incluso para ADMINISTRADOR.")
	public DashboardResponse obtener(@AuthenticationPrincipal CustomUserDetails principal) {
		return dashboardService.obtener(principal.getUsuario().getId());
	}
}
