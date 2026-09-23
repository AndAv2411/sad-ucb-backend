package bo.edu.ucb.saducb.modules.mpa.controller;

import bo.edu.ucb.saducb.modules.mpa.dto.MpaResponse;
import bo.edu.ucb.saducb.modules.mpa.service.MpaBorradorService;
import bo.edu.ucb.saducb.modules.mpa.service.MpaService;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
@Tag(name = "MPA", description = "Fase 5.2: estado del MPA, generación del borrador y subida de la versión final")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
public class MpaController {

	private static final String MIME_DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

	private final MpaService mpaService;
	private final MpaBorradorService mpaBorradorService;

	public MpaController(MpaService mpaService, MpaBorradorService mpaBorradorService) {
		this.mpaService = mpaService;
		this.mpaBorradorService = mpaBorradorService;
	}

	@GetMapping("/mpa")
	@Operation(
			summary = "Ver el estado del MPA",
			description = "bloqueado=true mientras la sub-fase esté PREPARADO o APROBADO; fechaBloqueo es cuándo se "
					+ "preparó. Una observación del revisor lo desbloquea. Nunca 404. Trae también advertencia: las "
					+ "sub-fases anteriores que siguen en «Por iniciar», con el mensaje ya armado, o null si no hay "
					+ "ninguna. Es un aviso, no un bloqueo: la pantalla lo muestra antes de subir la versión final.")
	public MpaResponse obtenerEstado(@PathVariable Long id) {
		return mpaService.obtenerEstado(id);
	}

	@GetMapping("/mpa/borrador")
	@Operation(
			summary = "Generar el borrador del MPA en .docx",
			description = "Compila los datos ya cargados en fases anteriores (antecedentes, objetivos, equipo, "
					+ "presupuesto, materialidad, riesgos); las secciones sin datos quedan como placeholder para "
					+ "completar en Word. Se genera al vuelo en cada llamada, no se guarda como evidencia.")
	public ResponseEntity<byte[]> generarBorrador(@PathVariable Long id) {
		byte[] docx = mpaBorradorService.generar(id);
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType(MIME_DOCX))
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"mpa-borrador.docx\"")
				.body(docx);
	}

	@PostMapping(value = "/mpa/final", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@Operation(
			summary = "Subir la versión final del MPA",
			description = "No bloquea nada: se pueden subir y borrar versiones hasta preparar la sub-fase. Con la "
					+ "sub-fase PREPARADO responde 409 (MPA bloqueado). Devuelve el mismo estado que el GET, "
					+ "advertencia incluida.")
	public MpaResponse subirFinal(
			@PathVariable Long id, @RequestParam MultipartFile archivo, @AuthenticationPrincipal CustomUserDetails principal) {
		return mpaService.subirFinal(id, archivo, principal.getUsuario().getId());
	}
}
