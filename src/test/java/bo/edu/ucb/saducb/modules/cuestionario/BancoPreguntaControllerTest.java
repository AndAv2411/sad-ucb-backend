package bo.edu.ucb.saducb.modules.cuestionario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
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
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * El banco de preguntas de control interno (V57, categorías desde V58): lo lee cualquiera, lo escribe el administrador;
 * las repetidas en una categoría no entran, y una categoría escrita de otra forma se une a la existente. Cada test usa
 * su propia categoría: el banco ya trae las 12 preguntas sembradas.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class BancoPreguntaControllerTest {

	private static final String PASSWORD = "clave12345";
	private static final String SEMBRADO = "Ventas y cuentas por cobrar";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Test
	void lasDoceDelChecklistEstanSembradasEnSuOrden() throws Exception {
		String lista = listar(token(RolSistema.USUARIO)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		List<String> textos = JsonPath.read(lista, "$[?(@.categoria == '" + SEMBRADO + "')].texto");
		assertThat(textos).hasSizeGreaterThanOrEqualTo(12);
		assertThat(textos.getFirst()).isEqualTo("Los procesos críticos de la empresa están identificados.");
		assertThat(textos.get(11)).isEqualTo("La dirección puede conocer pendientes sin preguntar a varias personas.");
		// Sin la escala de 0 a 4 del documento.
		assertThat(textos).noneMatch(t -> t.contains("No existe"));
	}

	@Test
	void soloElAdministradorEscribe() throws Exception {
		String usuario = token(RolSistema.USUARIO);
		crear(usuario, "Grupo " + UUID.randomUUID(), "¿Se concilia?").andExpect(status().isForbidden());
		lote(usuario, "{\"preguntas\":[{\"categoria\":\"X\",\"texto\":\"Y\"}]}").andExpect(status().isForbidden());
		mockMvc.perform(put("/api/v1/banco-preguntas/1")
						.header("Authorization", "Bearer " + usuario)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"categoria\":\"X\",\"texto\":\"Y\"}"))
				.andExpect(status().isForbidden());
		mockMvc.perform(delete("/api/v1/banco-preguntas/1").header("Authorization", "Bearer " + usuario))
				.andExpect(status().isForbidden());
	}

	@Test
	void elAdministradorAgregaEditaYBorraSinRepetidas() throws Exception {
		String admin = token(RolSistema.ADMINISTRADOR);
		String grupo = "Compras y pagos " + UUID.randomUUID();
		String cuerpo = crear(admin, "  " + grupo + " ", "  ¿Las compras tienen orden aprobada?  ")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.categoria").value(grupo))
				.andExpect(jsonPath("$.texto").value("¿Las compras tienen orden aprobada?"))
				.andReturn().getResponse().getContentAsString();
		long id = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();

		// La misma, sin signos, mayúsculas ni tildes: repetida.
		crear(admin, grupo, "las compras TIENEN orden aprobada")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(startsWith("texto:")));
		// En otro grupo sí entra; y un grupo escrito de otra forma se une al que ya existe.
		crear(admin, "Otro " + grupo, "¿Las compras tienen orden aprobada?").andExpect(status().isCreated());
		crear(admin, grupo.toUpperCase(), "¿Se compara con la factura?")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.categoria").value(grupo));

		mockMvc.perform(put("/api/v1/banco-preguntas/" + id)
						.header("Authorization", "Bearer " + admin)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"categoria\":\"%s\",\"texto\":\"¿Toda compra tiene orden aprobada?\",\"version\":\"%s\"}"
								.formatted(grupo, JsonPath.<String>read(cuerpo, "$.version"))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.texto").value("¿Toda compra tiene orden aprobada?"));
		// Con la versión vieja, 409.
		mockMvc.perform(put("/api/v1/banco-preguntas/" + id)
						.header("Authorization", "Bearer " + admin)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"categoria\":\"%s\",\"texto\":\"Otra\",\"version\":\"%s\"}"
								.formatted(grupo, JsonPath.<String>read(cuerpo, "$.version"))))
				.andExpect(status().isConflict());

		mockMvc.perform(delete("/api/v1/banco-preguntas/" + id).header("Authorization", "Bearer " + admin))
				.andExpect(status().isNoContent());
		String lista = listar(admin).andReturn().getResponse().getContentAsString();
		assertThat(JsonPath.<List<Integer>>read(lista, "$[*].id")).doesNotContain((int) id);
		mockMvc.perform(delete("/api/v1/banco-preguntas/" + id).header("Authorization", "Bearer " + admin))
				.andExpect(status().isNotFound());
	}

	// Lo que viene de un .csv: varios grupos de una vez; las repetidas (con el banco o en el mismo lote) se saltan.
	@Test
	void unLoteConVariosGruposSaltaLasRepetidas() throws Exception {
		String admin = token(RolSistema.ADMINISTRADOR);
		String g1 = "Nómina " + UUID.randomUUID();
		String g2 = "Tesorería " + UUID.randomUUID();
		crear(admin, g1, "¿Existe planilla firmada?").andExpect(status().isCreated());
		lote(admin, """
				{"preguntas":[
				  {"categoria":"%1$s","texto":"¿Se paga por transferencia?"},
				  {"categoria":"%1$s","texto":"se paga por transferencia"},
				  {"categoria":"%2$s","texto":"¿Se paga por transferencia?"},
				  {"categoria":"%1$s","texto":"¿Existe planilla firmada?"}]}""".formatted(g1, g2))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.creadas.length()").value(2))
				.andExpect(jsonPath("$.creadas[1].categoria").value(g2))
				.andExpect(jsonPath("$.omitidas").value(2));
		lote(admin, "{\"preguntas\":[]}").andExpect(status().isBadRequest());
		lote(admin, "{\"preguntas\":[{\"categoria\":\" \",\"texto\":\"Algo\"}]}").andExpect(status().isBadRequest());
	}

	// ------------------------------------------------------------------------------------------------------------

	private ResultActions listar(String token) throws Exception {
		return mockMvc.perform(get("/api/v1/banco-preguntas").header("Authorization", "Bearer " + token));
	}

	private ResultActions crear(String token, String categoria, String texto) throws Exception {
		return mockMvc.perform(post("/api/v1/banco-preguntas")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"categoria\":\"%s\",\"texto\":\"%s\"}".formatted(categoria, texto)));
	}

	private ResultActions lote(String token, String json) throws Exception {
		return mockMvc.perform(post("/api/v1/banco-preguntas/lote")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json));
	}

	private String token(RolSistema rol) throws Exception {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Banco");
		usuario.setEmail("test-" + UUID.randomUUID() + "@ucb.edu.bo");
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(rol);
		usuario.setActivo(true);
		usuarioRepository.save(usuario);
		String body = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(usuario.getEmail(), PASSWORD)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}
}
