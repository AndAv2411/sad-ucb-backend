package bo.edu.ucb.saducb.modules.seguridad.controller;

import bo.edu.ucb.saducb.modules.seguridad.dto.UsuarioCreateRequest;
import bo.edu.ucb.saducb.modules.seguridad.dto.UsuarioResponse;
import bo.edu.ucb.saducb.modules.seguridad.dto.UsuarioUpdateRequest;
import bo.edu.ucb.saducb.modules.seguridad.service.UsuarioService;
import bo.edu.ucb.saducb.security.CustomUserDetails;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/usuarios")
@Tag(name = "Usuarios", description = "Gestión de usuarios del sistema — requiere rol ADMINISTRADOR")
@SecurityRequirement(name = "bearerAuth")
public class UsuarioController {

	private final UsuarioService usuarioService;

	public UsuarioController(UsuarioService usuarioService) {
		this.usuarioService = usuarioService;
	}

	@GetMapping
	@Operation(
			summary = "Listar usuarios",
			description = "Listado paginado de todos los usuarios del sistema. `q` (opcional) busca texto parcial, "
					+ "sin distinguir mayúsculas, en nombre o email. `activo` (opcional) filtra por estado "
					+ "activo/inactivo. Ausentes o vacíos, el listado se comporta igual que sin filtros.")
	public PagedModel<UsuarioResponse> listar(
			@RequestParam(required = false) String q,
			@RequestParam(required = false) Boolean activo,
			Pageable pageable) {
		return new PagedModel<>(usuarioService.listar(q, activo, pageable));
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(
			summary = "Crear un usuario",
			description = "A diferencia de /auth/register, acá el ADMINISTRADOR elige el rolSistema del nuevo usuario.")
	public UsuarioResponse crear(@Valid @RequestBody UsuarioCreateRequest request) {
		return usuarioService.crear(request);
	}

	@PutMapping("/{id}")
	@Operation(
			summary = "Editar un usuario",
			description = "Actualiza nombre, email, rol y estado activo/inactivo. Un ADMINISTRADOR no puede "
					+ "desactivarse ni quitarse el rol a sí mismo (409): perdería el acceso en el acto. Sí puede "
					+ "hacérselo a otro administrador — el sistema admite varios.")
	public UsuarioResponse actualizar(
			@PathVariable Long id,
			@Valid @RequestBody UsuarioUpdateRequest request,
			@AuthenticationPrincipal CustomUserDetails principal) {
		return usuarioService.actualizar(id, request, principal.getUsuario().getId());
	}

	@DeleteMapping("/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(
			summary = "Desactivar un usuario",
			description = "Borrado lógico (activo = false). El usuario deja de poder loguearse; sus tokens vigentes "
					+ "también dejan de ser válidos al primer request siguiente. Un ADMINISTRADOR no puede "
					+ "desactivarse a sí mismo (409), mismo motivo que en PUT.")
	public void eliminar(@PathVariable Long id, @AuthenticationPrincipal CustomUserDetails principal) {
		usuarioService.eliminar(id, principal.getUsuario().getId());
	}
}
