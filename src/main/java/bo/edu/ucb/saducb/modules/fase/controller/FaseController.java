package bo.edu.ucb.saducb.modules.fase.controller;

import bo.edu.ucb.saducb.modules.fase.dto.FaseHistorialResponse;
import bo.edu.ucb.saducb.modules.fase.dto.FaseResponse;
import bo.edu.ucb.saducb.modules.fase.dto.ObservarRequest;
import bo.edu.ucb.saducb.modules.fase.service.FaseService;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import bo.edu.ucb.saducb.shared.ia.LimiteConsultasIa;
import bo.edu.ucb.saducb.shared.ia.UsoConsultasIa;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/fases")
@Tag(name = "Fases", description = "Máquina de estados de fase: preparar / retirar / aprobar / observar, e historial")
@SecurityRequirement(name = "bearerAuth")
public class FaseController {

	private final FaseService faseService;
	private final LimiteConsultasIa limiteConsultas;

	public FaseController(FaseService faseService, LimiteConsultasIa limiteConsultas) {
		this.faseService = faseService;
		this.limiteConsultas = limiteConsultas;
	}

	@GetMapping("/{id}")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(summary = "Ver una fase")
	public FaseResponse obtener(@PathVariable Long id) {
		return faseService.obtener(id);
	}

	@GetMapping("/{id}/historial")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(summary = "Historial de transiciones de una fase", description = "Append-only, ordenado del más reciente al más antiguo.")
	public List<FaseHistorialResponse> historial(@PathVariable Long id) {
		return faseService.historial(id);
	}

	@GetMapping("/{id}/consultas-ia")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(
			summary = "Consultas a la IA del proyecto de una fase",
			description = "Cuántas respondió la IA, el límite por proyecto y cuántas quedan; límite 0 significa sin "
					+ "límite. Al agotarlas, las sugerencias de 4.3, 5.1 y 5.3 responden 409 «Límite de consultas de IA».")
	public UsoConsultasIa consultasIa(@PathVariable Long id) {
		return limiteConsultas.uso(faseService.obtener(id).proyectoId());
	}

	@PostMapping("/{id}/preparar")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(
			summary = "Preparar (elaborar) una fase",
			description = "Transición NULL/OBSERVADO → PREPARADO. Cualquier miembro del proyecto (desde V37; antes solo "
					+ "SENIOR/JUNIOR). No requiere que fases anteriores estén aprobadas. Avisa a los revisores.")
	public FaseResponse preparar(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
		return faseService.preparar(id, principal.getUsuario().getId());
	}

	@PostMapping("/{id}/retirar")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(
			summary = "Retirar una fase de revisión",
			description = "Transición PREPARADO → estado previo: OBSERVADO si venía de una observación (el "
					+ "comentario sigue a la vista), NULL si no. Cualquier miembro (desde V37), para deshacer un "
					+ "\"preparar\" por error. 409 desde cualquier otro estado, incluido APROBADO. Queda en el "
					+ "historial con retirada=true y avisa a los revisores.")
	public FaseResponse retirar(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
		return faseService.retirar(id, principal.getUsuario().getId());
	}

	@PostMapping("/{id}/revisar")
	@PreAuthorize("@proyectoSecurity.puedeRevisarFase(#id, authentication)")
	@Operation(
			summary = "Revisar una fase",
			description = "Transición PREPARADO → REVISADO (V37). GERENTE, SUPERVISOR o SOCIO (el socio, desde el "
					+ "2026-09-30); puede ser quien la elaboró, y el socio que la revisa puede también aprobarla: cada firma "
					+ "queda con su nombre. Con la fase revisada el contenido queda bloqueado (409) hasta que el socio la "
					+ "apruebe, alguien la observe o se deshaga la revisión. Avisa al socio.")
	public FaseResponse revisar(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
		return faseService.revisar(id, principal.getUsuario().getId());
	}

	@PostMapping("/{id}/deshacer-revision")
	@PreAuthorize("@proyectoSecurity.puedeRevisarFase(#id, authentication)")
	@Operation(
			summary = "Deshacer la revisión de una fase",
			description = "Transición REVISADO → PREPARADO (V37). Quien puede revisar (gerente, supervisor o socio), para "
					+ "deshacer un \"revisar\" por error. "
					+ "409 desde cualquier otro estado, incluido APROBADO. Queda en el historial con retirada=true.")
	public FaseResponse deshacerRevision(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
		return faseService.deshacerRevision(id, principal.getUsuario().getId());
	}

	@PostMapping("/{id}/aprobar")
	@PreAuthorize("@proyectoSecurity.esSocioDeFase(#id, authentication)")
	@Operation(
			summary = "Aprobar una fase",
			description = "Transición REVISADO → APROBADO. Solo SOCIO (desde V37; antes aprobaba el revisor desde "
					+ "PREPARADO). Estado terminal: no existe endpoint para desaprobar.")
	public FaseResponse aprobar(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
		return faseService.aprobar(id, principal.getUsuario().getId());
	}

	@PostMapping("/{id}/observar")
	@PreAuthorize("@proyectoSecurity.esDireccionDeFase(#id, authentication)")
	@Operation(
			summary = "Observar una fase",
			description = "Transición PREPARADO/REVISADO → OBSERVADO. Revisores (GERENTE/SUPERVISOR) o SOCIO. El "
					+ "comentario es obligatorio. Avisa a quien la elaboró y al equipo operativo.")
	public FaseResponse observar(
			@PathVariable Long id,
			@Valid @RequestBody ObservarRequest request,
			@AuthenticationPrincipal CustomUserDetails principal) {
		return faseService.observar(id, principal.getUsuario().getId(), request.comentario());
	}
}
