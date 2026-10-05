package bo.edu.ucb.saducb.modules.fase;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.modules.fase.entity.EstadoFase;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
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

/**
 * Las marcas de «Completo» de los apartados de las fichas de texto (V46, 2026-10-04, pedido del autor: que un
 * apartado se dé por completo cuando lo marca una persona, no cuando la pantalla lo deduce).
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ApartadoControllerTest {

	private static final String PASSWORD = "clave12345";
	private static final String HUELLA = "{\"huella\":\"%s\"}";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private FaseRepository faseRepository;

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
				.andReturn()
				.getResponse()
				.getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	private record Escenario(String token, Long fase11, Long fase12, Long fase41) {
	}

	private Escenario armarEscenario(Usuario usuario) throws Exception {
		String token = token(usuario);
		String crearJson = """
				{"nombre":"Auditoria %s","razonSocial":"Empresa","fechaInicio":"2026-11-01",\
				"fechaFin":"2027-06-30","horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-2","rolCreador":"SENIOR","miembros":[]}"""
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
		List<Fase> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId);
		return new Escenario(token, id(fases, "1.1"), id(fases, "1.2"), id(fases, "4.1"));
	}

	private static Long id(List<Fase> fases, String codigo) {
		return fases.stream().filter(f -> f.getCodigo().equals(codigo)).findFirst().orElseThrow().getId();
	}

	private Escenario escenario() throws Exception {
		return armarEscenario(crearUsuario("Ana Quispe", RolSistema.USUARIO));
	}

	@Test
	void marcarDejaLaMarcaConQuienYCuando() throws Exception {
		Escenario e = escenario();
		mockMvc.perform(put("/api/v1/fases/" + e.fase11() + "/apartados/sectorEconomico")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(HUELLA.formatted("a1b2c3d4")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.clave").value("sectorEconomico"))
				.andExpect(jsonPath("$.huella").value("a1b2c3d4"))
				.andExpect(jsonPath("$.marcadoPorNombre").value("Ana Quispe"))
				.andExpect(jsonPath("$.marcadoEn").isNotEmpty());

		mockMvc.perform(get("/api/v1/fases/" + e.fase11() + "/apartados").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].marcadoPorNombre").value("Ana Quispe"));
	}

	/** Una marca por apartado: volver a marcar la reemplaza (la huella nueva es la del contenido de ahora). */
	@Test
	void volverAMarcarReemplazaLaHuella() throws Exception {
		Escenario e = escenario();
		for (String huella : List.of("aaaa", "bbbb")) {
			mockMvc.perform(put("/api/v1/fases/" + e.fase11() + "/apartados/competidores")
							.header("Authorization", "Bearer " + e.token())
							.contentType(MediaType.APPLICATION_JSON)
							.content(HUELLA.formatted(huella)))
					.andExpect(status().isOk());
		}
		mockMvc.perform(get("/api/v1/fases/" + e.fase11() + "/apartados").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].huella").value("bbbb"));
	}

	@Test
	void desmarcarQuitaLaMarcaYNoFallaSiNoEstaba() throws Exception {
		Escenario e = escenario();
		String url = "/api/v1/fases/" + e.fase12() + "/apartados/actividadPrincipal";
		mockMvc.perform(put(url)
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(HUELLA.formatted("ff00")))
				.andExpect(status().isOk());
		mockMvc.perform(delete(url).header("Authorization", "Bearer " + e.token())).andExpect(status().isNoContent());
		mockMvc.perform(delete(url).header("Authorization", "Bearer " + e.token())).andExpect(status().isNoContent());
		mockMvc.perform(get("/api/v1/fases/" + e.fase12() + "/apartados").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.length()").value(0));
	}

	/** Las claves son las de cada ficha: la de 1.2 no vale en 1.1, y 4.1 no tiene ficha de texto. */
	@Test
	void unApartadoQueLaSubFaseNoTieneDevuelve400() throws Exception {
		Escenario e = escenario();
		mockMvc.perform(put("/api/v1/fases/" + e.fase11() + "/apartados/actividadPrincipal")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(HUELLA.formatted("ab")))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.startsWith("clave:")));
		mockMvc.perform(put("/api/v1/fases/" + e.fase41() + "/apartados/sectorEconomico")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(HUELLA.formatted("ab")))
				.andExpect(status().isBadRequest());
	}

	@Test
	void unaHuellaQueNoEsHexadecimalDevuelve400() throws Exception {
		Escenario e = escenario();
		mockMvc.perform(put("/api/v1/fases/" + e.fase11() + "/apartados/sectorEconomico")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(HUELLA.formatted("no es hex")))
				.andExpect(status().isBadRequest());
		mockMvc.perform(put("/api/v1/fases/" + e.fase11() + "/apartados/sectorEconomico")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(HUELLA.formatted("a".repeat(65))))
				.andExpect(status().isBadRequest());
	}

	/** Marcar es escribir contenido: una sub-fase «Por iniciar» pasa a «En proceso», como al guardar el formulario. */
	@Test
	void marcarPasaLaSubFaseAEnProceso() throws Exception {
		Escenario e = escenario();
		mockMvc.perform(put("/api/v1/fases/" + e.fase11() + "/apartados/marcoNormativo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(HUELLA.formatted("12")))
				.andExpect(status().isOk());
		org.assertj.core.api.Assertions.assertThat(faseRepository.findById(e.fase11()).orElseThrow().getEstado())
				.isEqualTo(EstadoFase.EN_PROCESO);
	}

	/** Revisada, el contenido queda fijo (V37): tampoco se marca ni se desmarca. */
	@Test
	void enUnaSubFaseRevisadaNoSeMarcaNiSeDesmarca() throws Exception {
		Escenario e = escenario();
		Fase fase = faseRepository.findById(e.fase11()).orElseThrow();
		fase.setEstado(EstadoFase.REVISADO);
		faseRepository.save(fase);
		mockMvc.perform(put("/api/v1/fases/" + e.fase11() + "/apartados/sectorEconomico")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(HUELLA.formatted("ab")))
				.andExpect(status().isConflict());
		mockMvc.perform(delete("/api/v1/fases/" + e.fase11() + "/apartados/sectorEconomico")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isConflict());
	}

	@Test
	void quienNoEsMiembroNoVeNiMarca() throws Exception {
		Escenario e = escenario();
		String ajeno = token(crearUsuario("Ajeno", RolSistema.USUARIO));
		mockMvc.perform(get("/api/v1/fases/" + e.fase11() + "/apartados").header("Authorization", "Bearer " + ajeno))
				.andExpect(status().isForbidden());
		mockMvc.perform(put("/api/v1/fases/" + e.fase11() + "/apartados/sectorEconomico")
						.header("Authorization", "Bearer " + ajeno)
						.contentType(MediaType.APPLICATION_JSON)
						.content(HUELLA.formatted("ab")))
				.andExpect(status().isForbidden());
	}

	/** El administrador ve todos los proyectos pero no escribe en los que no es miembro (HANDOFF.md §5). */
	@Test
	void elAdministradorNoMiembroVePeroNoMarca() throws Exception {
		Escenario e = escenario();
		String admin = token(crearUsuario("Admin", RolSistema.ADMINISTRADOR));
		mockMvc.perform(get("/api/v1/fases/" + e.fase11() + "/apartados").header("Authorization", "Bearer " + admin))
				.andExpect(status().isOk());
		mockMvc.perform(put("/api/v1/fases/" + e.fase11() + "/apartados/sectorEconomico")
						.header("Authorization", "Bearer " + admin)
						.contentType(MediaType.APPLICATION_JSON)
						.content(HUELLA.formatted("ab")))
				.andExpect(status().isForbidden());
	}
}
