package bo.edu.ucb.saducb.modules.sistema.controller;

import bo.edu.ucb.saducb.modules.sistema.dto.EstadoSistemaResponse;
import bo.edu.ucb.saducb.modules.sistema.dto.RegistroSistemaResponse;
import bo.edu.ucb.saducb.modules.sistema.entity.RegistroSistema;
import bo.edu.ucb.saducb.modules.sistema.service.EstadoSistemaService;
import bo.edu.ucb.saducb.modules.sistema.service.RegistroSistemaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.OffsetDateTime;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * «Estado del sistema» (V66, pedido del panelista del 2026-10-16), solo para el administrador: la salud de cada servicio
 * y los errores técnicos recientes. Solo lectura, como la bitácora: los registros los escribe el sistema.
 */
@RestController
@RequestMapping("/api/v1/sistema")
@Tag(name = "Estado del sistema", description = "Salud de los servicios y errores recientes — requiere rol ADMINISTRADOR")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('ADMINISTRADOR')")
public class SistemaController {

	private final EstadoSistemaService estadoService;
	private final RegistroSistemaService registroService;

	public SistemaController(EstadoSistemaService estadoService, RegistroSistemaService registroService) {
		this.estadoService = estadoService;
		this.registroService = registroService;
	}

	@GetMapping("/estado")
	@Operation(
			summary = "Salud de backend, base e IA",
			description = "Cada servicio con estado FUNCIONANDO, SIN_RESPUESTA o APAGADA (la IA desactivada en la "
					+ "configuración), una frase y sus datos (versión, inicio, migración…). Además, los errores de las "
					+ "últimas 24 horas por origen, las consultas que respondió la IA en ese lapso y el enlace a los "
					+ "registros completos si está configurado (sad-ucb.sistema.enlace-registros). La IA se consulta en "
					+ "su /health con un tope de 3 s, y esa consulta no se registra como error.")
	public EstadoSistemaResponse estado() {
		return estadoService.estado();
	}

	@GetMapping("/registros")
	@Operation(
			summary = "Errores técnicos recientes",
			description = "Paginado, lo más reciente primero. Filtros opcionales: origen (BACKEND, FRONTEND, IA), nivel, "
					+ "q (texto en el mensaje o la ruta, o la referencia exacta que vio el usuario) y el rango desde/hasta "
					+ "en ISO-8601 con zona. Se borran solos pasados sad-ucb.sistema.retencion-dias (30 por defecto).")
	public PagedModel<RegistroSistemaResponse> registros(
			@RequestParam(required = false) RegistroSistema.Origen origen,
			@RequestParam(required = false) RegistroSistema.Nivel nivel,
			@RequestParam(required = false) String q,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime desde,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime hasta,
			@PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
		return new PagedModel<>(registroService.listar(origen, nivel, q, desde, hasta, pageable));
	}
}
