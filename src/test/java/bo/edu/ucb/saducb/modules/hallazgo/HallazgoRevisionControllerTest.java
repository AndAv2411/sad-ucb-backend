package bo.edu.ucb.saducb.modules.hallazgo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * La revisión de los hallazgos (V64, pedido P5 de la presentación del 2026-10-13): los revisores los aceptan o los
 * rechazan con motivo; un rechazado queda como registro (no se edita ni se borra, pero se puede aceptar); editar uno
 * aceptado lo vuelve a pendiente; la versión se compara y se puede usar dos veces seguidas.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class HallazgoRevisionControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	/** Ana creó el proyecto (SENIOR) y escribe; Bruno es GERENTE y revisa. */
	private record Escenario(Long proyectoId, Usuario anaUsuario, String ana, String bruno) {
	}

	private Usuario crearUsuario(String nombre, RolSistema rol) {
		Usuario usuario = new Usuario();
		usuario.setNombre(nombre);
		usuario.setEmail("test-" + UUID.randomUUID() + "@ucb.edu.bo");
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(rol);
		usuario.setActivo(true);
		return usuarioRepository.save(usuario);
	}

	private String token(Usuario usuario) throws Exception {
		String body = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(usuario.getEmail(), PASSWORD)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	private ResultActions como(String token, MockHttpServletRequestBuilder pedido, String cuerpo) throws Exception {
		pedido.header("Authorization", "Bearer " + token);
		if (cuerpo != null) {
			pedido.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
		}
		return mockMvc.perform(pedido);
	}

	private static String campo(ResultActions r, String ruta) throws Exception {
		Object valor = JsonPath.read(r.andReturn().getResponse().getContentAsString(), ruta);
		return valor == null ? null : valor.toString();
	}

	private Escenario armarEscenario() throws Exception {
		Usuario anaUsuario = crearUsuario("Ana Quispe", RolSistema.USUARIO);
		String ana = token(anaUsuario);
		Long proyectoId = Long.valueOf(campo(como(ana, post("/api/v1/proyectos"), """
				{"nombre":"Auditoria %s","razonSocial":"Embotelladora del Sur S.A.","fechaInicio":"2026-11-01",\
				"fechaFin":"2027-06-30","horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-2","rolCreador":"SENIOR","miembros":[]}"""
				.formatted(UUID.randomUUID())).andExpect(status().isCreated()), "$.id"));
		Usuario bruno = crearUsuario("Bruno Gerente", RolSistema.USUARIO);
		como(ana, post("/api/v1/proyectos/" + proyectoId + "/miembros"),
				"{\"usuarioId\":%d,\"rol\":\"GERENTE\"}".formatted(bruno.getId())).andExpect(status().isCreated());
		return new Escenario(proyectoId, anaUsuario, ana, token(bruno));
	}

	/** Un hallazgo de Ana; devuelve {id, version}. */
	private String[] hallazgo(Escenario e, String condicion) throws Exception {
		ResultActions r = como(e.ana(), post("/api/v1/proyectos/" + e.proyectoId() + "/hallazgos"),
				"{\"condicion\":\"" + condicion + "\"}")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.estado").value("PENDIENTE"));
		return new String[] {campo(r, "$.id"), campo(r, "$.version")};
	}

	private ResultActions editar(Escenario e, String[] h, String condicion) throws Exception {
		String version = h[1] == null ? "null" : "\"" + h[1] + "\"";
		return como(e.ana(), put("/api/v1/hallazgos/" + h[0]),
				"{\"condicion\":\"%s\",\"version\":%s}".formatted(condicion, version));
	}

	private ResultActions revisar(String token, String[] h, String accion, String motivo) throws Exception {
		String cuerpo = motivo == null
				? "{\"version\":\"%s\"}".formatted(h[1])
				: "{\"motivo\":\"%s\",\"version\":\"%s\"}".formatted(motivo, h[1]);
		return como(token, post("/api/v1/hallazgos/" + h[0] + "/" + accion), cuerpo);
	}

	/** La versión devuelta sirve para el próximo cambio, dos veces seguidas (Postgres redondea la marca de tiempo). */
	@Test
	void laVersionDevueltaSirveParaElSiguienteCambio() throws Exception {
		Escenario e = armarEscenario();
		String[] h = hallazgo(e, "Las facturas no se numeran.");
		String vieja = h[1];
		h[1] = campo(editar(e, h, "Las facturas no se numeran en orden.").andExpect(status().isOk()), "$.version");
		h[1] = campo(editar(e, h, "Las facturas no se numeran correlativamente.").andExpect(status().isOk()), "$.version");
		editar(e, new String[] {h[0], vieja}, "otra").andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Conflicto de edición"));
		// Sin versión no se compara (los clientes de antes de V64).
		editar(e, new String[] {h[0], null}, "sin versión").andExpect(status().isOk());
	}

	@Test
	void seAceptaOSeRechazaYElRechazadoQuedaComoRegistro() throws Exception {
		Escenario e = armarEscenario();
		String[] h = hallazgo(e, "Las facturas no se numeran.");

		// Aceptar: queda a nombre de Bruno; editar el texto lo vuelve a pendiente.
		ResultActions aceptado = revisar(e.bruno(), h, "aceptar", null)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("ACEPTADO"))
				.andExpect(jsonPath("$.revisadoPorNombre").value("Bruno Gerente"));
		h[1] = campo(aceptado, "$.version");
		ResultActions editado = editar(e, h, "Las facturas no se numeran correlativamente.")
				.andExpect(jsonPath("$.estado").value("PENDIENTE"))
				.andExpect(jsonPath("$.revisadoPor").value(nullValue()));
		h[1] = campo(editado, "$.version");

		// Rechazar exige motivo y avisa a quien lo escribió.
		revisar(e.bruno(), h, "rechazar", "  ").andExpect(status().isBadRequest());
		ResultActions rechazado = revisar(e.bruno(), h, "rechazar", "No es un hallazgo: es una política de la empresa")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("RECHAZADO"))
				.andExpect(jsonPath("$.motivoRechazo").value("No es un hallazgo: es una política de la empresa"));
		h[1] = campo(rechazado, "$.version");
		assertThat(jdbcTemplate.queryForObject(
						"SELECT COUNT(*) FROM notificacion WHERE usuario_id = ? AND mensaje LIKE ?",
						Long.class, e.anaUsuario().getId(), "Bruno Gerente rechazó un hallazgo que registraste: No es%"))
				.isEqualTo(1L);

		// Rechazado: no se edita ni se borra, y sigue en la lista.
		editar(e, h, "corregido").andExpect(status().isConflict()).andExpect(jsonPath("$.title").value("Hallazgo rechazado"));
		como(e.ana(), delete("/api/v1/hallazgos/" + h[0]), null)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Hallazgo rechazado"));
		como(e.ana(), get("/api/v1/proyectos/" + e.proyectoId() + "/hallazgos"), null)
				.andExpect(jsonPath("$[0].estado").value("RECHAZADO"));

		// Un revisor puede aceptarlo después; entonces sí se borra.
		revisar(e.bruno(), h, "aceptar", null).andExpect(status().isOk()).andExpect(jsonPath("$.motivoRechazo").value(nullValue()));
		como(e.ana(), delete("/api/v1/hallazgos/" + h[0]), null).andExpect(status().isNoContent());

		assertThat(jdbcTemplate.queryForList(
						"SELECT tipo FROM actividad_proyecto WHERE proyecto_id = ? AND tipo LIKE 'HALLAZGO%' ORDER BY id",
						String.class, e.proyectoId()))
				.containsExactly("HALLAZGO_CREADO", "HALLAZGO_ACEPTADO", "HALLAZGO_RECHAZADO", "HALLAZGO_ACEPTADO",
						"HALLAZGO_BORRADO");
	}

	@Test
	void soloRevisanGerenteSupervisorOSocioYConLaVersion() throws Exception {
		Escenario e = armarEscenario();
		String[] h = hallazgo(e, "Las facturas no se numeran.");
		revisar(e.ana(), h, "aceptar", null).andExpect(status().isForbidden());
		String admin = token(crearUsuario("Admin", RolSistema.ADMINISTRADOR));
		revisar(admin, h, "aceptar", null).andExpect(status().isForbidden());
		como(e.bruno(), post("/api/v1/hallazgos/" + h[0] + "/aceptar"), "{}").andExpect(status().isBadRequest());
		revisar(e.bruno(), new String[] {h[0], "2020-01-01T00:00:00Z"}, "aceptar", null).andExpect(status().isConflict());
		revisar(e.bruno(), new String[] {"999999999", h[1]}, "aceptar", null).andExpect(status().isForbidden());
	}
}
