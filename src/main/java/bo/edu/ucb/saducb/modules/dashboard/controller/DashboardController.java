package bo.edu.ucb.saducb.modules.dashboard.controller;

import bo.edu.ucb.saducb.modules.dashboard.dto.DashboardGerencialResponse;
import bo.edu.ucb.saducb.modules.dashboard.dto.DashboardResponse;
import bo.edu.ucb.saducb.modules.dashboard.service.DashboardGerencialService;
import bo.edu.ucb.saducb.modules.dashboard.service.DashboardService;
import bo.edu.ucb.saducb.modules.nota.service.RecordatoriosDeNotas;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
@Tag(name = "Dashboard", description = "Resumen agregado para la pantalla principal del usuario autenticado")
@SecurityRequirement(name = "bearerAuth")
public class DashboardController {

	private final DashboardService dashboardService;
	private final RecordatoriosDeNotas recordatoriosDeNotas;
	private final DashboardGerencialService dashboardGerencialService;

	public DashboardController(
			DashboardService dashboardService,
			DashboardGerencialService dashboardGerencialService,
			RecordatoriosDeNotas recordatoriosDeNotas) {
		this.dashboardService = dashboardService;
		this.recordatoriosDeNotas = recordatoriosDeNotas;
		this.dashboardGerencialService = dashboardGerencialService;
	}

	@GetMapping
	@Operation(
			summary = "Dashboard del usuario autenticado",
			description = "Proyectos recientes (donde el usuario es miembro), contadores por estado y "
					+ "notificaciones no leídas. Siempre autoscoped al usuario del token, incluso para ADMINISTRADOR.")
	public DashboardResponse obtener(@AuthenticationPrincipal CustomUserDetails principal) {
		// Los recordatorios de las notas que vencen hoy o mañana (V50) se generan acá, antes de contar los avisos sin
		// leer: la campana pide este endpoint en cualquier pantalla, así que es «cuando la persona abre la aplicación».
		recordatoriosDeNotas.recordar(principal.getUsuario().getId());
		return dashboardService.obtener(principal.getUsuario().getId());
	}

	@GetMapping("/gerencial")
	@PreAuthorize("hasRole('ADMINISTRADOR')")
	@Operation(
			summary = "Panel gerencial del administrador",
			description = "Sobre todos los proyectos del sistema (o los de `periodo`: AAAA-N o SIN_PERIODO): proyectos "
					+ "por período y estado, el estado de cada sub-fase y cuántas veces se observó. Solo ADMINISTRADOR.")
	public DashboardGerencialResponse gerencial(@RequestParam(required = false) String periodo) {
		return dashboardGerencialService.obtener(periodo);
	}
}
