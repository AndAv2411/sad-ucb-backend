package bo.edu.ucb.saducb.modules.mpa.controller;

import bo.edu.ucb.saducb.modules.mpa.dto.MpaResponse;
import bo.edu.ucb.saducb.modules.mpa.service.MpaService;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/fases/{id}")
@Tag(name = "MPA", description = "Fase 5.2: estado del MPA y subida de la versión final")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
public class MpaController {

	private final MpaService mpaService;

	public MpaController(MpaService mpaService) {
		this.mpaService = mpaService;
	}

	@GetMapping("/mpa")
	@Operation(summary = "Ver el estado del MPA", description = "200 con bloqueado=false si todavía no se subió la versión final.")
	public MpaResponse obtenerEstado(@PathVariable Long id) {
		return mpaService.obtenerEstado(id);
	}

	@PostMapping(value = "/mpa/final", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@Operation(summary = "Subir la versión final del MPA", description = "Marca el MPA como bloqueado automáticamente.")
	public MpaResponse subirFinal(
			@PathVariable Long id, @RequestParam MultipartFile archivo, @AuthenticationPrincipal CustomUserDetails principal) {
		return mpaService.subirFinal(id, archivo, principal.getUsuario().getId());
	}
}
