package bo.edu.ucb.saducb.modules.muestreo.controller;

import bo.edu.ucb.saducb.modules.muestreo.dto.PruebaMuestreoResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.EjecutarPruebaRequest;
import bo.edu.ucb.saducb.modules.muestreo.dto.MuestreoConfiguracionRequest;
import bo.edu.ucb.saducb.modules.muestreo.dto.MuestreoConfiguracionResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.MuestreoCrearRequest;
import bo.edu.ucb.saducb.modules.muestreo.dto.MuestreoResumenResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.ObservacionesResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.PartidasEspecificasRequest;
import bo.edu.ucb.saducb.modules.muestreo.dto.PoblacionPaginadaResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.PoblacionResumenResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.PoblacionVistaPreviaResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.ResultadoMuestreoResponse;
import bo.edu.ucb.saducb.modules.muestreo.dto.SorteoHistorialResponse;
import bo.edu.ucb.saducb.modules.muestreo.service.MuestreoService;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Sub-fase 4.2 (V39): muestreo aleatorio simple de registros, reproducible por semilla, como el "Random Record Sampling"
 * de IDEA. Varios muestreos por sub-fase, uno por población.
 */
@RestController
@Tag(name = "Muestreo", description = "Muestreo aleatorio simple de registros por semilla (sub-fase 4.2), uno por población")
@SecurityRequirement(name = "bearerAuth")
public class MuestreoController {

	private final MuestreoService muestreoService;

	public MuestreoController(MuestreoService muestreoService) {
		this.muestreoService = muestreoService;
	}

	// --- Por sub-fase -------------------------------------------------------------------------------

	@GetMapping("/api/v1/fases/{id}/muestreos")
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(summary = "Los muestreos de la sub-fase", description = "En el orden en que se crearon. Vacía si no hay ninguno.")
	public List<MuestreoResumenResponse> listar(@PathVariable Long id) {
		return muestreoService.listar(id);
	}

	@PostMapping("/api/v1/fases/{id}/muestreos")
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(summary = "Crear un muestreo", description = "Solo con el nombre (\"Cuentas por cobrar\"). 409 con la fase revisada o aprobada.")
	public MuestreoConfiguracionResponse crear(@PathVariable Long id, @Valid @RequestBody MuestreoCrearRequest request) {
		return muestreoService.crear(id, request.nombre());
	}

	@PostMapping(value = "/api/v1/fases/{id}/muestreos/vista-previa", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@PreAuthorize("@proyectoSecurity.esMiembroDeFase(#id, authentication)")
	@Operation(
			summary = "Vista previa cruda del Excel de población",
			description = "No guarda nada: devuelve las hojas visibles y hasta 30 filas desde `desdeFila` (1-based), para "
					+ "elegir la fila del encabezado y las columnas antes de importar.")
	public PoblacionVistaPreviaResponse vistaPrevia(
			@PathVariable Long id,
			@RequestParam("archivo") MultipartFile archivo,
			@RequestParam(required = false) Integer hoja,
			@RequestParam(required = false) Integer desdeFila) {
		return muestreoService.vistaPrevia(archivo, hoja, desdeFila);
	}

	// --- Por muestreo -------------------------------------------------------------------------------

	@GetMapping("/api/v1/muestreos/{id}")
	@PreAuthorize("@proyectoSecurity.esMiembroDeMuestreo(#id, authentication)")
	@Operation(summary = "Ver un muestreo: población, ficha, parámetros del sorteo y si hay un sorteo vigente")
	public MuestreoConfiguracionResponse obtener(@PathVariable Long id) {
		return muestreoService.obtenerConfiguracion(id);
	}

	@PutMapping("/api/v1/muestreos/{id}")
	@PreAuthorize("@proyectoSecurity.esMiembroDeMuestreo(#id, authentication)")
	@Operation(
			summary = "Guardar nombre, ficha y parámetros del sorteo",
			description = "Parámetros de IDEA: `tamanoMuestra`, `semilla` (null = se genera al sortear), `registroDesde`/"
					+ "`registroHasta` (null = toda la población) y `permitirDuplicados`. Cambiar un parámetro deja sin efecto "
					+ "el sorteo vigente; cambiar la ficha, no. 409 si `version` no coincide.")
	public MuestreoConfiguracionResponse actualizar(@PathVariable Long id, @Valid @RequestBody MuestreoConfiguracionRequest request) {
		return muestreoService.actualizarConfiguracion(id, request);
	}

	@DeleteMapping("/api/v1/muestreos/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("@proyectoSecurity.esMiembroDeMuestreo(#id, authentication)")
	@Operation(summary = "Borrar un muestreo", description = "Con su población y su muestra. El Excel importado queda en las evidencias.")
	public void eliminar(@PathVariable Long id) {
		muestreoService.eliminar(id);
	}

	@PostMapping(value = "/api/v1/muestreos/{id}/poblacion", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	@ResponseStatus(HttpStatus.CREATED)
	@PreAuthorize("@proyectoSecurity.esMiembroDeMuestreo(#id, authentication)")
	@Operation(
			summary = "Importar la población",
			description = "Reemplazo completo: borra la población anterior, las partidas específicas y el sorteo. Las cuatro "
					+ "columnas son opcionales, el saldo también (un registro sin saldo se importa y puede salir sorteado), "
					+ "pero hace falta al menos una. Los registros se numeran 1..N en el orden del archivo: ese es el "
					+ "número de registro del sorteo.")
	public PoblacionResumenResponse importarPoblacion(
			@PathVariable Long id,
			@RequestParam("archivo") MultipartFile archivo,
			@RequestParam(required = false) String nombrePoblacion,
			@RequestParam(required = false) Integer hoja,
			@RequestParam int filaHeader,
			@RequestParam(required = false) Integer colNumeroFila,
			@RequestParam(required = false) Integer colCodigo,
			@RequestParam(required = false) Integer colCliente,
			@RequestParam(required = false) Integer colSaldo,
			@AuthenticationPrincipal CustomUserDetails principal) {
		return muestreoService.importarPoblacion(
				id, archivo, nombrePoblacion, hoja, filaHeader, colNumeroFila, colCodigo, colCliente, colSaldo,
				principal.getUsuario().getId());
	}

	@GetMapping("/api/v1/muestreos/{id}/poblacion")
	@PreAuthorize("@proyectoSecurity.esMiembroDeMuestreo(#id, authentication)")
	@Operation(
			summary = "La población importada, paginada, buscada, filtrada y ordenada",
			description = "`buscar`: en el código y la descripción, y si es un número también el registro con ese número. "
					+ "`soloPartidas`: solo las partidas específicas guardadas. `ordenarPor`: la clave de una columna "
					+ "(`posicion`, `numero`, `codigo`, `cliente`, `saldo`, o `c0`, `c1`… las del Excel) y `direccion` "
					+ "`ASC` o `DESC`; por defecto, por número de registro. `filtro` (repetible): `columna:modo:valor`, "
					+ "con modo `CONTIENE`, `EMPIEZA`, `NO_CONTIENE` o `IGUAL` en cualquier columna, y `MAYOR`, "
					+ "`MAYOR_O_IGUAL`, `MENOR` o `MENOR_O_IGUAL` en las numéricas (`columnasNumericas`); se combinan "
					+ "con Y. Solo cambian la vista: el sorteo siempre usa el número de registro.")
	public PoblacionPaginadaResponse obtenerPoblacion(
			@PathVariable Long id,
			@RequestParam(required = false) String buscar,
			@RequestParam(defaultValue = "false") boolean soloPartidas,
			@RequestParam(required = false) String ordenarPor,
			@RequestParam(defaultValue = "ASC") Sort.Direction direccion,
			@RequestParam(required = false) List<String> filtro,
			Pageable pageable) {
		return muestreoService.obtenerPoblacion(id, buscar, soloPartidas, ordenarPor, direccion, filtro, pageable);
	}

	@PostMapping("/api/v1/muestreos/{id}/partidas-especificas")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("@proyectoSecurity.esMiembroDeMuestreo(#id, authentication)")
	@Operation(
			summary = "Marcar partidas específicas",
			description = "Reemplazo completo del conjunto. Se examinan enteras y no entran al sorteo; deja sin efecto el sorteo vigente.")
	public void actualizarPartidasEspecificas(@PathVariable Long id, @Valid @RequestBody PartidasEspecificasRequest request) {
		muestreoService.actualizarPartidasEspecificas(id, request);
	}

	@GetMapping("/api/v1/muestreos/{id}/observaciones")
	@PreAuthorize("@proyectoSecurity.esMiembroDeMuestreo(#id, authentication)")
	@Operation(
			summary = "Resumen de las observaciones sobre la población",
			description = "Cuántos registros cumple cada regla: saldo sobre la materialidad de ejecución de 4.1, sin saldo, "
					+ "negativo, en cero y código repetido. El detalle está en `/observaciones.txt`.")
	public ObservacionesResponse observaciones(@PathVariable Long id) {
		return muestreoService.observaciones(id);
	}

	// Sin `produces`, a propósito, igual que el .xlsx de abajo: el tipo lo fija la respuesta. Con `produces`, una petición
	// con `Accept: application/json` —la que manda el cliente HTTP del frontend— no encontraba el endpoint y terminaba en
	// 500: la descarga andaba con curl y en el ensayo, pero no desde el botón (encontrado el 2026-09-30).
	@GetMapping("/api/v1/muestreos/{id}/observaciones.txt")
	@PreAuthorize("@proyectoSecurity.esMiembroDeMuestreo(#id, authentication)")
	@Operation(summary = "Observaciones registro por registro, para descargar (.txt)")
	public ResponseEntity<byte[]> observacionesTexto(@PathVariable Long id) {
		byte[] contenido = muestreoService.observacionesTexto(id).getBytes(StandardCharsets.UTF_8);
		return ResponseEntity.ok()
				.contentType(new MediaType("text", "plain", StandardCharsets.UTF_8))
				.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
						.filename("observaciones-muestreo-" + id + ".txt", StandardCharsets.UTF_8)
						.build()
						.toString())
				.body(contenido);
	}

	@PostMapping("/api/v1/muestreos/{id}/ejecutar")
	@PreAuthorize("@proyectoSecurity.esMiembroDeMuestreo(#id, authentication)")
	@Operation(
			summary = "Sortear",
			description = "Muestreo aleatorio simple sobre los registros del rango que no son partida específica. Sin "
					+ "semilla, se genera una y queda guardada. Con la misma población, partidas, tamaño, rango y semilla, "
					+ "sale siempre la misma selección. 400 si falta la población, el tamaño o la justificación del tamaño "
					+ "(al menos 20 caracteres, V75), o si sin duplicados se piden más registros de los que hay. Queda en el "
					+ "historial de sorteos.")
	public ResultadoMuestreoResponse ejecutar(@PathVariable Long id) {
		return muestreoService.ejecutar(id);
	}

	@PostMapping("/api/v1/muestreos/{id}/prueba")
	@PreAuthorize("@proyectoSecurity.esMiembroDeMuestreo(#id, authentication)")
	@Operation(
			summary = "Sorteo de prueba",
			description = "Los mismos parámetros que la muestra con otra semilla (o la misma, para comprobar que se "
					+ "reproduce), sin tocar la muestra ni la versión del muestreo. Se guarda, y la siguiente prueba la "
					+ "reemplaza. Sin semilla, se genera una. Mismas validaciones que «Sortear» (400); 409 si la sub-fase "
					+ "está revisada o aprobada.")
	public PruebaMuestreoResponse ejecutarPrueba(
			@PathVariable Long id, @Valid @RequestBody(required = false) EjecutarPruebaRequest request) {
		return muestreoService.ejecutarPrueba(id, request == null ? null : request.semilla());
	}

	@GetMapping("/api/v1/muestreos/{id}/prueba")
	@PreAuthorize("@proyectoSecurity.esMiembroDeMuestreo(#id, authentication)")
	@Operation(
			summary = "El sorteo de prueba guardado, comparado con la muestra",
			description = "`ejecutadoEn` en null y `elementos` vacío si no hay prueba (o si un cambio de parámetros la "
					+ "dejó sin efecto). `coincidenConLaMuestra`: cuántos de la prueba están en la muestra.")
	public PruebaMuestreoResponse prueba(@PathVariable Long id) {
		return muestreoService.prueba(id);
	}

	@GetMapping("/api/v1/muestreos/{id}/sorteos")
	@PreAuthorize("@proyectoSecurity.esMiembroDeMuestreo(#id, authentication)")
	@Operation(
			summary = "Historial de sorteos",
			description = "Todos los sorteos del muestreo, del más reciente al más antiguo: cada «Sortear» (MUESTRA) y "
					+ "cada sorteo de prueba (PRUEBA), con quién, cuándo, los parámetros copiados tal como estaban y la "
					+ "justificación del tamaño. No se borran al volver a sortear ni al cambiar un parámetro, para que el "
					+ "revisor vea cuántas veces se sorteó. `vigente`: el que dio la muestra que está en pie.")
	public List<SorteoHistorialResponse> historial(@PathVariable Long id) {
		return muestreoService.historial(id);
	}

	@GetMapping("/api/v1/muestreos/{id}/resultado.xlsx")
	@PreAuthorize("@proyectoSecurity.esMiembroDeMuestreo(#id, authentication)")
	@Operation(
			summary = "El resultado del sorteo vigente, para descargar (.xlsx)",
			description = "Papel de trabajo en Excel con tres hojas: «Muestra» (parámetros que reproducen el sorteo, "
					+ "firmas de la sub-fase 4.2, registros y total), «Ficha de la prueba» y «Población» (todos los registros, "
					+ "con los de la muestra marcados). Los saldos van como números; la semilla, como texto, para no perder "
					+ "cifras. Se genera al vuelo. 409 «Sin sorteo» si todavía no se sorteó.")
	public ResponseEntity<byte[]> resultadoExcel(@PathVariable Long id) {
		MuestreoService.ArchivoGenerado archivo = muestreoService.resultadoExcel(id);
		return ResponseEntity.ok()
				.contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
				.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
						.filename(archivo.nombre(), StandardCharsets.UTF_8)
						.build()
						.toString())
				.body(archivo.contenido());
	}

	@GetMapping("/api/v1/muestreos/{id}/resultado")
	@PreAuthorize("@proyectoSecurity.esMiembroDeMuestreo(#id, authentication)")
	@Operation(summary = "El sorteo vigente, con los parámetros que lo reproducen", description = "`elementos` vacío si no hay sorteo vigente.")
	public ResultadoMuestreoResponse resultado(@PathVariable Long id) {
		return muestreoService.resultado(id);
	}
}
