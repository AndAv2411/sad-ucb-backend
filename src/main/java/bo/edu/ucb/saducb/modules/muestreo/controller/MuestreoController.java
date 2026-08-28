package bo.edu.ucb.saducb.modules.muestreo.controller;

import bo.edu.ucb.saducb.modules.muestreo.dto.MuestreoConfiguracionRequest;
import bo.edu.ucb.saducb.modules.muestreo.dto.MuestreoConfiguracionResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.MuestreoElementoResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.PartidasEspecificasRequest;
import bo.edu.ucb.saducb.modules.muestreo.dto.PoblacionPaginadaResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.PoblacionResumenResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.PoblacionVistaPreviaResponse;
import bo.edu.ucb.saducb.modules.muestreo.service.MuestreoService;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/fases/{id}/muestreo")
@Tag(name = "Muestreo", description = "Fase 4.2: muestreo de auditoría")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
public class MuestreoController {

	private final MuestreoService muestreoService;

	public MuestreoController(MuestreoService muestreoService) {
		this.muestreoService = muestreoService;
	}

	@PostMapping(value = "/poblacion/vista-previa", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@Operation(
			summary = "Vista previa cruda del Excel de población",
			description = "Primeras ~15 filas, todas las columnas, sin persistir nada. Para que el usuario elija fila de encabezado y columnas.")
	public PoblacionVistaPreviaResponse vistaPrevia(@PathVariable Long id, @RequestParam MultipartFile archivo) {
		return muestreoService.subirPoblacionVistaPrevia(archivo);
	}

	@PostMapping(value = "/poblacion", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(summary = "Importar la población", description = "Reemplazo completo. También guarda el archivo original como evidencia.")
	public PoblacionResumenResponse subirPoblacion(
			@PathVariable Long id,
			@RequestParam MultipartFile archivo,
			@RequestParam(required = false) String nombrePoblacion,
			@RequestParam int filaHeader,
			@RequestParam int colNumeroFila,
			@RequestParam int colCodigo,
			@RequestParam int colCliente,
			@RequestParam int colSaldo,
			@AuthenticationPrincipal CustomUserDetails principal) {
		return muestreoService.subirPoblacion(
				id, archivo, nombrePoblacion, filaHeader, colNumeroFila, colCodigo, colCliente, colSaldo, principal.getUsuario().getId());
	}

	@GetMapping("/poblacion")
	@Operation(summary = "Vista previa paginada de la población importada, con totales")
	public PoblacionPaginadaResponse obtenerPoblacion(@PathVariable Long id, Pageable pageable) {
		return muestreoService.obtenerPoblacion(id, pageable);
	}

	@PostMapping("/partidas-especificas")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Marcar partidas específicas", description = "Reemplazo completo del conjunto seleccionado, identificación manual del auditor.")
	public void actualizarPartidasEspecificas(@PathVariable Long id, @Valid @RequestBody PartidasEspecificasRequest request) {
		muestreoService.actualizarPartidasEspecificas(id, request);
	}

	@GetMapping
	@Operation(summary = "Ver el cuestionario de configuración del muestreo")
	public MuestreoConfiguracionResponse obtenerConfiguracion(@PathVariable Long id) {
		return muestreoService.obtenerConfiguracion(id);
	}

	@PutMapping
	@Operation(summary = "Guardar el cuestionario de configuración del muestreo")
	public MuestreoConfiguracionResponse actualizarConfiguracion(
			@PathVariable Long id, @Valid @RequestBody MuestreoConfiguracionRequest request) {
		return muestreoService.actualizarConfiguracion(id, request);
	}

	@PostMapping("/ejecutar")
	@Operation(summary = "Calcular intervalo/tamaño y correr la selección sistemática")
	public List<MuestreoElementoResponse> ejecutar(@PathVariable Long id) {
		return muestreoService.ejecutar(id);
	}

	@GetMapping("/resultado")
	@Operation(summary = "Ver el resultado del muestreo ejecutado")
	public List<MuestreoElementoResponse> obtenerResultado(@PathVariable Long id) {
		return muestreoService.obtenerResultado(id);
	}

	@PostMapping("/confirmar")
	@Operation(summary = "Confirmar el muestreo", description = "Solo valida que ya se ejecutó; no cambia el estado de la fase.")
	public List<MuestreoElementoResponse> confirmar(@PathVariable Long id) {
		return muestreoService.confirmar(id);
	}
}
