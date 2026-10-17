package bo.edu.ucb.saducb.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

/**
 * Un cambio de membresía se aplica en la petición siguiente, sin esperar a que venza el TTL de
 * {@link ProyectoMembresiaCache}.
 *
 * Cada test consulta primero con el permiso viejo, a propósito: es lo que lo deja cacheado. Sin esa
 * consulta previa pasarían aunque la caché no se invalidara nunca, que era el estado hasta el 2026-09-16.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ProyectoMembresiaCacheInvalidacionTest {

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

	private String token(Usuario usuario) throws Exception {
		String body = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"%s"}""".formatted(usuario.getEmail(), PASSWORD)))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	private Long crearProyecto(String token) throws Exception {
		String body = mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"nombre":"Auditoria %s","razonSocial":"Empresa","fechaInicio":"2026-01-01",\
								"fechaFin":"2026-06-30","moneda":"BOB","periodo":"2026-1","rolCreador":"GERENTE","miembros":[]}"""
								.formatted(UUID.randomUUID())))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return ((Number) JsonPath.read(body, "$.id")).longValue();
	}

	private void agregarMiembro(String token, Long proyectoId, Usuario usuario, String rol) throws Exception {
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"usuarioId\":%d,\"rol\":\"%s\"}".formatted(usuario.getId(), rol)))
				.andExpect(status().isCreated());
	}

	private void cambiarRol(String token, Long proyectoId, Usuario usuario, String rol, int statusEsperado)
			throws Exception {
		mockMvc.perform(put("/api/v1/proyectos/" + proyectoId + "/miembros/" + usuario.getId())
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"rol\":\"%s\"}".formatted(rol)))
				.andExpect(status().is(statusEsperado));
	}

	private void verProyecto(String token, Long proyectoId, int statusEsperado) throws Exception {
		mockMvc.perform(get("/api/v1/proyectos/" + proyectoId).header("Authorization", "Bearer " + token))
				.andExpect(status().is(statusEsperado));
	}

	// El caso del bug: el invitado abre el aviso (403, queda cacheado "no es miembro"), acepta y entra enseguida.
	@Test
	void aceptarInvitacionDaAccesoEnseguidaAunqueAntesSeHayaConsultadoElProyecto() throws Exception {
		String tokenGerente = token(crearUsuario());
		Long proyectoId = crearProyecto(tokenGerente);
		Usuario invitado = crearUsuario();
		String tokenInvitado = token(invitado);

		String creada = mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/invitaciones")
						.header("Authorization", "Bearer " + tokenGerente)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"%s\",\"rol\":\"JUNIOR\"}".formatted(invitado.getEmail())))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long invitacionId = ((Number) JsonPath.read(creada, "$.id")).longValue();

		verProyecto(tokenInvitado, proyectoId, 403);

		mockMvc.perform(post("/api/v1/invitaciones/" + invitacionId + "/aceptar")
						.header("Authorization", "Bearer " + tokenInvitado))
				.andExpect(status().isOk());

		verProyecto(tokenInvitado, proyectoId, 200);
	}

	// Agregar un miembro directamente también le da acceso enseguida.
	@Test
	void agregarMiembroDaAccesoEnseguida() throws Exception {
		String tokenGerente = token(crearUsuario());
		Long proyectoId = crearProyecto(tokenGerente);
		Usuario nuevo = crearUsuario();
		String tokenNuevo = token(nuevo);

		verProyecto(tokenNuevo, proyectoId, 403);
		agregarMiembro(tokenGerente, proyectoId, nuevo, "SENIOR");
		verProyecto(tokenNuevo, proyectoId, 200);
	}

	// A quien se quita del proyecto se le corta el acceso en la petición siguiente, no un minuto después.
	@Test
	void quitarMiembroCortaElAccesoEnseguida() throws Exception {
		String tokenGerente = token(crearUsuario());
		Long proyectoId = crearProyecto(tokenGerente);
		agregarMiembro(tokenGerente, proyectoId, crearUsuario(), "SENIOR");
		Usuario quitado = crearUsuario();
		agregarMiembro(tokenGerente, proyectoId, quitado, "JUNIOR");
		String tokenQuitado = token(quitado);

		verProyecto(tokenQuitado, proyectoId, 200);

		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/miembros/" + quitado.getId())
						.header("Authorization", "Bearer " + tokenGerente))
				.andExpect(status().isNoContent());

		verProyecto(tokenQuitado, proyectoId, 403);
	}

	// Un rol cambiado rige enseguida, en las dos direcciones: el ascendido gana permisos de revisor y el degradado los pierde.
	@Test
	void cambiarRolRigeEnseguida() throws Exception {
		String tokenGerente = token(crearUsuario());
		Long proyectoId = crearProyecto(tokenGerente);
		Usuario otro = crearUsuario();
		agregarMiembro(tokenGerente, proyectoId, otro, "SENIOR");
		Usuario junior = crearUsuario();
		agregarMiembro(tokenGerente, proyectoId, junior, "JUNIOR");
		String tokenJunior = token(junior);

		// Cambiar roles es de revisores: como JUNIOR, 403 (y queda cacheado JUNIOR).
		cambiarRol(tokenJunior, proyectoId, otro, "JUNIOR", 403);

		cambiarRol(tokenGerente, proyectoId, junior, "SUPERVISOR", 200);
		cambiarRol(tokenJunior, proyectoId, otro, "JUNIOR", 200);

		cambiarRol(tokenGerente, proyectoId, junior, "SENIOR", 200);
		cambiarRol(tokenJunior, proyectoId, otro, "SENIOR", 403);
	}
}
