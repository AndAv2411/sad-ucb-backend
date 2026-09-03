package bo.edu.ucb.saducb.modules.proyecto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ProyectoControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private Usuario crearUsuario(RolSistema rolSistema) {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario " + rolSistema);
		usuario.setEmail("test-" + UUID.randomUUID() + "@ucb.edu.bo");
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(rolSistema);
		usuario.setActivo(true);
		return usuarioRepository.save(usuario);
	}

	private String token(String email) throws Exception {
		String loginJson = """
				{"email":"%s","password":"%s"}""".formatted(email, PASSWORD);
		String body = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content(loginJson))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	private Long crearProyecto(String token, String rolCreador, String miembrosJson) throws Exception {
		String body = """
				{"nombre":"Auditoria %s","razonSocial":"Empresa de Prueba S.A.","fechaInicio":"2026-01-01",\
				"fechaFin":"2026-06-30","horasPresupuestadas":500,"moneda":"BOB","rolCreador":"%s","miembros":%s}"""
				.formatted(UUID.randomUUID(), rolCreador, miembrosJson);
		String response = mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return ((Number) JsonPath.read(response, "$.id")).longValue();
	}

	// Crear un proyecto siembra automáticamente las 11 sub-fases (5 grupos padre) y agrega al creador como miembro con el rol elegido.
	@Test
	void crearProyectoSiembraFasesYAgregaCreadorComoMiembro() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());

		Long proyectoId = crearProyecto(token, "SENIOR", "[]");

		mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/fases").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(5))
				.andExpect(jsonPath("$[0].fases.length()").value(2))
				.andExpect(jsonPath("$[4].fases.length()").value(2))
				.andExpect(jsonPath("$[0].fases[0].estado").doesNotExist());

		mockMvc.perform(
						get("/api/v1/proyectos/" + proyectoId + "/miembros").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].usuarioId").value(creador.getId()))
				.andExpect(jsonPath("$[0].rol").value("SENIOR"));
	}

	// Un usuario que no es miembro del proyecto recibe 403 tanto en GET como en PUT — no alcanza con estar logueado.
	@Test
	void noMiembroRecibe403EnGetYPut() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		Long proyectoId = crearProyecto(token(creador.getEmail()), "GERENTE", "[]");

		Usuario ajeno = crearUsuario(RolSistema.USUARIO);
		String tokenAjeno = token(ajeno.getEmail());

		mockMvc.perform(get("/api/v1/proyectos/" + proyectoId).header("Authorization", "Bearer " + tokenAjeno))
				.andExpect(status().isForbidden());

		String updateJson = """
				{"nombre":"x","razonSocial":"y","fechaInicio":"2026-01-01","fechaFin":"2026-06-30",\
				"horasPresupuestadas":100,"moneda":"BOB"}""";
		mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
						.header("Authorization", "Bearer " + tokenAjeno)
						.contentType(MediaType.APPLICATION_JSON)
						.content(updateJson))
				.andExpect(status().isForbidden());
	}

	// Editar el proyecto y agregar miembros no requiere ser revisor — cualquier miembro (incluido un operativo) puede hacerlo.
	@Test
	void miembroOperativoPuedeEditarProyectoYAgregarMiembros() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "JUNIOR", "[]");

		String updateJson = """
				{"nombre":"Nombre editado","razonSocial":"Razon editada","fechaInicio":"2026-01-01",\
				"fechaFin":"2026-06-30","horasPresupuestadas":800,"moneda":"USD"}""";
		mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(updateJson))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nombre").value("Nombre editado"));

		Usuario nuevoMiembro = crearUsuario(RolSistema.USUARIO);
		String agregarJson = """
				{"usuarioId":%d,"rol":"SUPERVISOR"}""".formatted(nuevoMiembro.getId());
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(agregarJson))
				.andExpect(status().isCreated());
	}

	// SUPERADMIN puede ver cualquier proyecto sin ser miembro — bypass total de la membresía por rol de sistema.
	@Test
	void superadminAccedeSinSerMiembro() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		Long proyectoId = crearProyecto(token(creador.getEmail()), "GERENTE", "[]");

		Usuario admin = crearUsuario(RolSistema.SUPERADMIN);
		mockMvc.perform(get("/api/v1/proyectos/" + proyectoId).header("Authorization", "Bearer " + token(admin.getEmail())))
				.andExpect(status().isOk());
	}

	// GET /proyectos solo lista los proyectos donde el usuario es miembro; SUPERADMIN ve los de todos.
	@Test
	void listarProyectosFiltraPorMembresiaYSuperadminVeTodos() throws Exception {
		Usuario userA = crearUsuario(RolSistema.USUARIO);
		String tokenA = token(userA.getEmail());
		String marcaA = "marca-a-" + UUID.randomUUID();
		crearProyectoConNombre(tokenA, marcaA);

		Usuario userB = crearUsuario(RolSistema.USUARIO);
		String tokenB = token(userB.getEmail());
		String marcaB = "marca-b-" + UUID.randomUUID();
		crearProyectoConNombre(tokenB, marcaB);

		String listaA = mockMvc.perform(
						get("/api/v1/proyectos?size=200").header("Authorization", "Bearer " + tokenA))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		assertThat(listaA).contains(marcaA);
		assertThat(listaA).doesNotContain(marcaB);

		Usuario admin = crearUsuario(RolSistema.SUPERADMIN);
		String listaAdmin = mockMvc.perform(
						get("/api/v1/proyectos?size=200").header("Authorization", "Bearer " + token(admin.getEmail())))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		assertThat(listaAdmin).contains(marcaA);
		assertThat(listaAdmin).contains(marcaB);
	}

	private void crearProyectoConNombre(String token, String nombre) throws Exception {
		String body = """
				{"nombre":"%s","razonSocial":"Empresa","fechaInicio":"2026-01-01","fechaFin":"2026-06-30",\
				"horasPresupuestadas":500,"moneda":"BOB","rolCreador":"GERENTE","miembros":[]}"""
				.formatted(nombre);
		mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated());
	}

	// Ciclo completo de gestión de miembros: agregar da 201, agregar el mismo usuario de nuevo da 409,
	// cambiar el rol de un miembro existente funciona, y quitarlo lo saca de la lista.
	@Test
	void agregarMiembroDuplicadoConflicto_cambiarRol_quitarMiembro() throws Exception {
		// Creador operativo (no revisor) para que la baja final de "otro" no choque con el guard de
		// balance de roles (ver noSePuedeRomperElBalanceMinimoDeRoles) — acá no interesan los roles.
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "SENIOR", "[]");

		Usuario otro = crearUsuario(RolSistema.USUARIO);
		String agregarJson = """
				{"usuarioId":%d,"rol":"JUNIOR"}""".formatted(otro.getId());

		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(agregarJson))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(agregarJson))
				.andExpect(status().isConflict());

		mockMvc.perform(put("/api/v1/proyectos/" + proyectoId + "/miembros/" + otro.getId())
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"rol":"SENIOR"}"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.rol").value("SENIOR"));

		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/miembros/" + otro.getId())
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isNoContent());

		mockMvc.perform(
						get("/api/v1/proyectos/" + proyectoId + "/miembros").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1));
	}

	// El "Progreso %" mide sub-fases con contenido cargado (ya pasaron por PREPARADO), no aprobación —
	// prepara ambas sub-fases de la fase padre 1 sin aprobar ninguna y confirma que el progreso ya está al 100%.
	@Test
	void progresoMideContenidoPreparadoNoAprobacion() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "JUNIOR", "[]");

		String fasesJson = mockMvc.perform(
						get("/api/v1/proyectos/" + proyectoId + "/fases").header("Authorization", "Bearer " + token))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long fase11Id = ((Number) JsonPath.read(fasesJson, "$[0].fases[0].id")).longValue();
		Long fase12Id = ((Number) JsonPath.read(fasesJson, "$[0].fases[1].id")).longValue();

		mockMvc.perform(post("/api/v1/fases/" + fase11Id + "/preparar").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/v1/fases/" + fase12Id + "/preparar").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/fases").header("Authorization", "Bearer " + token))
				.andExpect(jsonPath("$[0].progresoPorcentaje").value(100))
				.andExpect(jsonPath("$[0].fases[0].estado").value("PREPARADO"))
				.andExpect(jsonPath("$[1].progresoPorcentaje").value(0));
	}

	// Si el proyecto ya tiene un revisor y un operativo, no se puede sacar al único operativo (quedaría
	// sin nadie que pueda preparar fases) ni degradar al único revisor a un rol operativo.
	@Test
	void noSePuedeRomperElBalanceMinimoDeRoles() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "GERENTE", "[]");

		Usuario operativo = crearUsuario(RolSistema.USUARIO);
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"usuarioId\":%d,\"rol\":\"SENIOR\"}".formatted(operativo.getId())));

		// Sacar al único operativo (queda un revisor, pero cero operativos) — 409.
		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/miembros/" + operativo.getId())
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isConflict());

		// Degradar al único revisor a un rol operativo (quedarían dos operativos, cero revisores) — 409.
		mockMvc.perform(put("/api/v1/proyectos/" + proyectoId + "/miembros/" + creador.getId())
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"rol":"JUNIOR"}"""))
				.andExpect(status().isConflict());

		// Con un segundo revisor, sacar a uno de los dos sigue funcionando (queda 1 revisor + 1 operativo).
		Usuario segundoRevisor = crearUsuario(RolSistema.USUARIO);
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"usuarioId\":%d,\"rol\":\"SUPERVISOR\"}".formatted(segundoRevisor.getId())));

		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/miembros/" + creador.getId())
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isNoContent());
	}

	// No se puede quitar al último miembro de un proyecto — dejaría el proyecto huérfano (nadie podría
	// volver a agregar a nadie salvo SUPERADMIN). Con 2 miembros, sacar uno sigue funcionando igual que siempre.
	@Test
	void noSePuedeQuitarAlUltimoMiembro() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "GERENTE", "[]");

		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/miembros/" + creador.getId())
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isConflict());

		// SUPERVISOR (revisor, igual que el creador GERENTE) para no cruzarse con el guard de balance de
		// roles (ver noSePuedeRomperElBalanceMinimoDeRoles) — acá solo interesa el guard del último miembro.
		Usuario otro = crearUsuario(RolSistema.USUARIO);
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"usuarioId\":%d,\"rol\":\"SUPERVISOR\"}".formatted(otro.getId())));

		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/miembros/" + creador.getId())
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isNoContent());
	}

	// Borrar el proyecto (físico) está restringido a un revisor (GERENTE/SUPERVISOR) — el creador operativo solo, no puede.
	@Test
	void eliminarProyectoRequiereRevisor() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "SENIOR", "[]");

		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId).header("Authorization", "Bearer " + token))
				.andExpect(status().isForbidden());

		Usuario revisor = crearUsuario(RolSistema.USUARIO);
		String agregarJson = """
				{"usuarioId":%d,"rol":"GERENTE"}""".formatted(revisor.getId());
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(agregarJson))
				.andExpect(status().isCreated());

		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId).header("Authorization", "Bearer " + token(revisor.getEmail())))
				.andExpect(status().isNoContent());
	}

	// fechaFin anterior a fechaInicio rechaza con 400 al crear el proyecto.
	@Test
	void crearProyectoConFechasInvalidasDevuelve400() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		String body = """
				{"nombre":"x","razonSocial":"y","fechaInicio":"2026-06-30","fechaFin":"2026-01-01",\
				"horasPresupuestadas":100,"moneda":"BOB","rolCreador":"GERENTE","miembros":[]}""";
		mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isBadRequest());
	}
}
