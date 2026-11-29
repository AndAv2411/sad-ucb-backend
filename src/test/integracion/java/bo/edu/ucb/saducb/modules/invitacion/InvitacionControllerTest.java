package bo.edu.ucb.saducb.modules.invitacion;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
class InvitacionControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	private Usuario crearUsuario() {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario " + UUID.randomUUID());
		usuario.setEmail("test-" + UUID.randomUUID() + "@ucb.edu.bo");
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(RolSistema.USUARIO);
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

	private record Escenario(String token, Long proyectoId) {
	}

	private Escenario armarEscenario() throws Exception {
		Usuario usuario = crearUsuario();
		String token = token(usuario.getEmail());
		String crearJson = """
				{"nombre":"Auditoria %s","razonSocial":"Empresa","fechaInicio":"2026-01-01",\
				"fechaFin":"2026-06-30","horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-1","rolCreador":"GERENTE","miembros":[]}"""
				.formatted(UUID.randomUUID());
		String response = mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearJson))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long proyectoId = ((Number) JsonPath.read(response, "$.id")).longValue();
		return new Escenario(token, proyectoId);
	}

	private String invitacionJson(String email, String rol) {
		return """
				{"email":"%s","rol":"%s"}""".formatted(email, rol);
	}

	// Invitar a un usuario real por email crea la invitacion en estado PENDIENTE.
	@Test
	void crearInvitacionPorEmail() throws Exception {
		Escenario e = armarEscenario();
		Usuario invitado = crearUsuario();

		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/invitaciones")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(invitacionJson(invitado.getEmail(), "SENIOR")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.estado").value("PENDIENTE"))
				.andExpect(jsonPath("$.rolPropuesto").value("SENIOR"))
				.andExpect(jsonPath("$.usuarioInvitadoId").value(invitado.getId()));

		// La notificación dice el rol como se lee en pantalla, no el nombre interno (visto en el piloto, 2026-10-16).
		mockMvc.perform(get("/api/v1/notificaciones").header("Authorization", "Bearer " + token(invitado.getEmail())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].mensaje").value(org.hamcrest.Matchers.endsWith("\" como Senior")));
	}

	// El email de la invitación se busca sin distinguir mayúsculas: escrito con otra capitalización, encuentra la cuenta.
	@Test
	void invitarConElEmailEnOtraCapitalizacionEncuentraLaCuenta() throws Exception {
		Escenario e = armarEscenario();
		Usuario invitado = crearUsuario();

		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/invitaciones")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(invitacionJson(" " + invitado.getEmail().toUpperCase(), "JUNIOR")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.usuarioInvitadoId").value(invitado.getId()));
	}

	// Invitar a un email que no corresponde a ninguna cuenta registrada — 404, no se manda invitacion al aire.
	@Test
	void emailInexistenteDevuelve404() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/invitaciones")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(invitacionJson("nadie-" + UUID.randomUUID() + "@ucb.edu.bo", "SENIOR")))
				.andExpect(status().isNotFound());
	}

	// Invitar a alguien que ya es miembro del proyecto — 409.
	@Test
	void invitarAMiembroExistenteDevuelve409() throws Exception {
		Escenario e = armarEscenario();
		Usuario yaMiembro = crearUsuario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/miembros")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"usuarioId\":%d,\"rol\":\"JUNIOR\"}".formatted(yaMiembro.getId())));

		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/invitaciones")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(invitacionJson(yaMiembro.getEmail(), "JUNIOR")))
				.andExpect(status().isConflict());
	}

	// Dos invitaciones pendientes seguidas al mismo usuario en el mismo proyecto — la segunda es 409.
	@Test
	void invitacionDuplicadaPendienteDevuelve409() throws Exception {
		Escenario e = armarEscenario();
		Usuario invitado = crearUsuario();

		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/invitaciones")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content(invitacionJson(invitado.getEmail(), "SENIOR")));

		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/invitaciones")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(invitacionJson(invitado.getEmail(), "JUNIOR")))
				.andExpect(status().isConflict());
	}

	// Aceptar una invitacion crea el ProyectoMiembro con el rol propuesto, y el invitado ya puede ver el proyecto.
	@Test
	void aceptarInvitacionCreaMembresia() throws Exception {
		Escenario e = armarEscenario();
		Usuario invitado = crearUsuario();
		String tokenInvitado = token(invitado.getEmail());

		String creada = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/invitaciones")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(invitacionJson(invitado.getEmail(), "SENIOR")))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long invitacionId = ((Number) JsonPath.read(creada, "$.id")).longValue();

		mockMvc.perform(post("/api/v1/invitaciones/" + invitacionId + "/aceptar")
						.header("Authorization", "Bearer " + tokenInvitado))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("ACEPTADA"));

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId()).header("Authorization", "Bearer " + tokenInvitado))
				.andExpect(status().isOk());
	}

	// Rechazar una invitacion no crea membresia — el proyecto sigue sin ser visible para ese usuario.
	@Test
	void rechazarInvitacionNoCreaMembresia() throws Exception {
		Escenario e = armarEscenario();
		Usuario invitado = crearUsuario();
		String tokenInvitado = token(invitado.getEmail());

		String creada = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/invitaciones")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(invitacionJson(invitado.getEmail(), "JUNIOR")))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long invitacionId = ((Number) JsonPath.read(creada, "$.id")).longValue();

		mockMvc.perform(post("/api/v1/invitaciones/" + invitacionId + "/rechazar")
						.header("Authorization", "Bearer " + tokenInvitado))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("RECHAZADA"));

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId()).header("Authorization", "Bearer " + tokenInvitado))
				.andExpect(status().isForbidden());
	}

	// Aceptar/rechazar la invitacion de otra persona — 403 (el guard de seguridad @proyectoSecurity.esInvitado
	// corta antes de que el service llegue a evaluar nada).
	@Test
	void responderInvitacionAjenaDevuelve403() throws Exception {
		Escenario e = armarEscenario();
		Usuario invitado = crearUsuario();
		Usuario ajeno = crearUsuario();
		String tokenAjeno = token(ajeno.getEmail());

		String creada = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/invitaciones")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(invitacionJson(invitado.getEmail(), "JUNIOR")))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long invitacionId = ((Number) JsonPath.read(creada, "$.id")).longValue();

		mockMvc.perform(post("/api/v1/invitaciones/" + invitacionId + "/aceptar")
						.header("Authorization", "Bearer " + tokenAjeno))
				.andExpect(status().isForbidden());
	}

	// Aceptar dos veces la misma invitacion — la segunda es 409 (ya fue respondida).
	@Test
	void aceptarDosVecesDevuelve409() throws Exception {
		Escenario e = armarEscenario();
		Usuario invitado = crearUsuario();
		String tokenInvitado = token(invitado.getEmail());

		String creada = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/invitaciones")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(invitacionJson(invitado.getEmail(), "JUNIOR")))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long invitacionId = ((Number) JsonPath.read(creada, "$.id")).longValue();

		mockMvc.perform(post("/api/v1/invitaciones/" + invitacionId + "/aceptar")
				.header("Authorization", "Bearer " + tokenInvitado));

		mockMvc.perform(post("/api/v1/invitaciones/" + invitacionId + "/aceptar")
						.header("Authorization", "Bearer " + tokenInvitado))
				.andExpect(status().isConflict());
	}

	// GET /invitaciones (propias) solo muestra las PENDIENTE del usuario autenticado.
	@Test
	void listarPropiasSoloMuestraPendientes() throws Exception {
		Escenario e = armarEscenario();
		Usuario invitado = crearUsuario();
		String tokenInvitado = token(invitado.getEmail());

		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/invitaciones")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content(invitacionJson(invitado.getEmail(), "JUNIOR")));

		mockMvc.perform(get("/api/v1/invitaciones").header("Authorization", "Bearer " + tokenInvitado))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].estado").value("PENDIENTE"));
	}

	// Cancelar una invitación pendiente la borra — deja de aparecer en las propias del invitado.
	@Test
	void cancelarInvitacionPendiente() throws Exception {
		Escenario e = armarEscenario();
		Usuario invitado = crearUsuario();
		String tokenInvitado = token(invitado.getEmail());

		String creada = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/invitaciones")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(invitacionJson(invitado.getEmail(), "JUNIOR")))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long invitacionId = ((Number) JsonPath.read(creada, "$.id")).longValue();

		mockMvc.perform(delete("/api/v1/invitaciones/" + invitacionId).header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/v1/invitaciones").header("Authorization", "Bearer " + tokenInvitado))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(0));
	}

	// Cancelar una invitación ya respondida (aceptada) — 409, no tiene sentido cancelar algo que ya se resolvió.
	@Test
	void cancelarInvitacionYaRespondidaDevuelve409() throws Exception {
		Escenario e = armarEscenario();
		Usuario invitado = crearUsuario();
		String tokenInvitado = token(invitado.getEmail());

		String creada = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/invitaciones")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(invitacionJson(invitado.getEmail(), "JUNIOR")))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long invitacionId = ((Number) JsonPath.read(creada, "$.id")).longValue();

		mockMvc.perform(post("/api/v1/invitaciones/" + invitacionId + "/aceptar")
				.header("Authorization", "Bearer " + tokenInvitado));

		mockMvc.perform(delete("/api/v1/invitaciones/" + invitacionId).header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isConflict());
	}

	// Cancelar no es privativo de quien mandó la invitación — cualquier miembro del proyecto puede,
	// mismo nivel de permiso que crearla. Un ajeno al proyecto sí recibe 403.
	@Test
	void cancelarInvitacionAjenaAlProyectoDevuelve403() throws Exception {
		Escenario e = armarEscenario();
		Usuario invitado = crearUsuario();
		Usuario ajeno = crearUsuario();
		String tokenAjeno = token(ajeno.getEmail());

		String creada = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/invitaciones")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(invitacionJson(invitado.getEmail(), "JUNIOR")))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long invitacionId = ((Number) JsonPath.read(creada, "$.id")).longValue();

		mockMvc.perform(delete("/api/v1/invitaciones/" + invitacionId).header("Authorization", "Bearer " + tokenAjeno))
				.andExpect(status().isForbidden());
	}

	// Un usuario ajeno al proyecto no puede invitar ni listar invitaciones — 403.
	@Test
	void noMiembroRecibe403() throws Exception {
		Escenario e = armarEscenario();
		Usuario ajeno = crearUsuario();
		String tokenAjeno = token(ajeno.getEmail());

		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/invitaciones")
						.header("Authorization", "Bearer " + tokenAjeno)
						.contentType(MediaType.APPLICATION_JSON)
						.content(invitacionJson(ajeno.getEmail(), "JUNIOR")))
				.andExpect(status().isForbidden());

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/invitaciones").header("Authorization", "Bearer " + tokenAjeno))
				.andExpect(status().isForbidden());
	}

	// Revisión del 2026-11-29 (#2): cualquier miembro invitaba con cualquier rol, también SOCIO, y un estudiante se
	// invitaba con una segunda cuenta como socio para aprobarse y calificarse. Con dirección en el proyecto, solo la
	// dirección invita con un rol de dirección; un operativo sigue invitando con roles operativos.
	@Test
	void unOperativoNoInvitaConRolDeDireccionSiElProyectoYaTieneDireccion() throws Exception {
		Escenario e = armarEscenario(); // el creador es GERENTE
		Usuario junior = crearUsuario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/miembros")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"usuarioId\":%d,\"rol\":\"JUNIOR\"}".formatted(junior.getId())))
				.andExpect(status().isCreated());
		String tokenJunior = token(junior.getEmail());

		for (String rol : new String[] {"SOCIO", "GERENTE", "SUPERVISOR"}) {
			Usuario otraCuenta = crearUsuario();
			mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/invitaciones")
							.header("Authorization", "Bearer " + tokenJunior)
							.contentType(MediaType.APPLICATION_JSON)
							.content(invitacionJson(otraCuenta.getEmail(), rol)))
					.andExpect(status().isForbidden())
					.andExpect(jsonPath("$.title").value("Rol de dirección"));
		}
		Usuario companero = crearUsuario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/invitaciones")
						.header("Authorization", "Bearer " + tokenJunior)
						.contentType(MediaType.APPLICATION_JSON)
						.content(invitacionJson(companero.getEmail(), "SENIOR")))
				.andExpect(status().isCreated());
		// La dirección sí invita con un rol de dirección.
		Usuario socio = crearUsuario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/invitaciones")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(invitacionJson(socio.getEmail(), "SOCIO")))
				.andExpect(status().isCreated());
	}
}
