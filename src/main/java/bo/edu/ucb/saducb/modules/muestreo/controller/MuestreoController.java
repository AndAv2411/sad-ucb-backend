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
			description = "Primeras ~15 filas, todas las columnas, sin persistir nada. Para que el usuario elija fila de encabezado y columnas. "
					+ "Trae además las hojas visibles del libro (hojas: [{indice, nombre}]) y la previsualizada (hoja). hoja es opcional: "
					+ "sin ella se usa la primera visible; una que no existe o está oculta da 400.")
	public PoblacionVistaPreviaResponse vistaPrevia(
			@PathVariable Long id, @RequestParam MultipartFile archivo, @RequestParam(required = false) Integer hoja) {
		return muestreoService.subirPoblacionVistaPrevia(archivo, hoja);
	}

	@PostMapping(value = "/poblacion", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(
			summary = "Importar la población",
			description = "Reemplazo completo. También guarda el archivo original como evidencia. hoja (opcional) es el indice que "
					+ "devolvió la vista previa: sin ella se usa la primera hoja visible, igual que en la vista previa. colSaldo es "
					+ "obligatoria; colNumeroFila, colCodigo y colCliente son opcionales (sin colNumeroFila se usa el número de fila "
					+ "del Excel). Se omiten, y se informan en la respuesta, los clientes sin saldo y las filas que no identifican a "
					+ "nadie (totales). Los saldos escritos como texto aceptan 2.181,61 y 2,181.61; un guion o paréntesis es negativo.")
	public PoblacionResumenResponse subirPoblacion(
			@PathVariable Long id,
			@RequestParam MultipartFile archivo,
			@RequestParam(required = false) String nombrePoblacion,
			@RequestParam(required = false) Integer hoja,
			@RequestParam int filaHeader,
			@RequestParam(required = false) Integer colNumeroFila,
			@RequestParam(required = false) Integer colCodigo,
			@RequestParam(required = false) Integer colCliente,
			@RequestParam int colSaldo,
			@AuthenticationPrincipal CustomUserDetails principal) {
		return muestreoService.subirPoblacion(
				id, archivo, nombrePoblacion, hoja, filaHeader, colNumeroFila, colCodigo, colCliente, colSaldo, principal.getUsuario().getId());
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
	@Operation(
			summary = "Ver el cuestionario de configuración del muestreo",
			description = "Trae la población importada, lo que contestó el auditor, el cálculo derivado (calculo: riesgo de "
					+ "aceptación incorrecta, factor de confiabilidad, factor de expansión, intervalo y tamaño) y la corrida ya "
					+ "ejecutada (ejecucion), si la hay. calculo es null mientras falte materialidad o riesgo.")
	public MuestreoConfiguracionResponse obtenerConfiguracion(@PathVariable Long id) {
		return muestreoService.obtenerConfiguracion(id);
	}

	@PutMapping
	@Operation(
			summary = "Guardar el cuestionario de configuración del muestreo",
			description = "Cuatro decisiones del auditor: materialidad de ejecución, incorrección esperada, riesgo de "
					+ "incorrección material y si hay otros procedimientos sustantivos. El factor de confiabilidad ya no se "
					+ "teclea: se deriva del riesgo (NIA 530). Guardar invalida la muestra ya ejecutada.")
	public MuestreoConfiguracionResponse actualizarConfiguracion(
			@PathVariable Long id, @Valid @RequestBody MuestreoConfiguracionRequest request) {
		return muestreoService.actualizarConfiguracion(id, request);
	}

	@PostMapping("/ejecutar")
	@Operation(
			summary = "Calcular intervalo/tamaño y correr la selección sistemática",
			description = "Calcula sobre la población sujeta a muestreo —los saldos positivos que no son partida "
					+ "específica— y selecciona con arranque aleatorio recorriendo un intervalo monetario. 400 si falta la "
					+ "materialidad, falta el riesgo o no hay población importada.")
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
