package bo.edu.ucb.saducb.modules.cuestionario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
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

/**
 * El orden y las secciones del cuestionario de la 3.1 (V61, pedidos P3 y P4 de la presentación del 2026-10-13): las
 * preguntas nuevas van al final, las secciones son de un ciclo con nombre único, reordenar no es editar (no cambia el
 * estado ni la versión), un orden que no coincide con el ciclo es un 409, y borrar una sección conserva sus preguntas.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class CuestionarioOrdenControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private FaseRepository faseRepository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	/** Ana creó el proyecto (SENIOR) y escribe; Bruno es GERENTE y revisa; ventas y compras son ciclos. */
	private record Escenario(Long fase31, String ana, String bruno, Long ventas, Long compras) {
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

	private ResultActions como(String token, org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder pedido,
			String cuerpo) throws Exception {
		pedido.header("Authorization", "Bearer " + token);
		if (cuerpo != null) {
			pedido.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
		}
		return mockMvc.perform(pedido);
	}

	private Long id(ResultActions r) throws Exception {
		return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	private Escenario armarEscenario() throws Exception {
		String ana = token(crearUsuario("Ana Quispe", RolSistema.USUARIO));
		Long proyectoId = id(como(ana, post("/api/v1/proyectos"), """
				{"nombre":"Auditoria %s","razonSocial":"Empresa","fechaInicio":"2026-11-01",\
				"fechaFin":"2027-06-30","horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-2","rolCreador":"SENIOR","miembros":[]}"""
				.formatted(UUID.randomUUID())).andExpect(status().isCreated()));
		Usuario bruno = crearUsuario("Bruno Gerente", RolSistema.USUARIO);
		como(ana, post("/api/v1/proyectos/" + proyectoId + "/miembros"),
				"{\"usuarioId\":%d,\"rol\":\"GERENTE\"}".formatted(bruno.getId())).andExpect(status().isCreated());
		Map<String, Long> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId).stream()
				.collect(Collectors.toMap(Fase::getCodigo, Fase::getId));
		Long ventas = id(como(ana, post("/api/v1/proyectos/" + proyectoId + "/ciclos"), "{\"nombre\":\"Ventas\"}")
				.andExpect(status().isCreated()));
		Long compras = id(como(ana, post("/api/v1/proyectos/" + proyectoId + "/ciclos"), "{\"nombre\":\"Compras\"}")
				.andExpect(status().isCreated()));
		return new Escenario(fases.get("3.1"), ana, token(bruno), ventas, compras);
	}

	private Long pregunta(Escenario e, Long cicloId, String texto, Long seccionId) throws Exception {
		String seccion = seccionId == null ? "" : ",\"seccionId\":" + seccionId;
		return id(como(e.ana(), post("/api/v1/fases/" + e.fase31() + "/preguntas-cuestionario"),
				"{\"cicloId\":" + cicloId + ",\"texto\":\"" + texto + "\"" + seccion + "}").andExpect(status().isCreated()));
	}

	private ResultActions crearSeccion(Escenario e, Long cicloId, String nombre) throws Exception {
		return como(e.ana(), post("/api/v1/fases/" + e.fase31() + "/secciones-cuestionario"),
				"{\"cicloId\":" + cicloId + ",\"nombre\":\"" + nombre + "\"}");
	}

	private ResultActions ordenar(Escenario e, Long cicloId, List<Long> secciones, String preguntas) throws Exception {
		return como(e.ana(), put("/api/v1/fases/" + e.fase31() + "/preguntas-cuestionario/orden"),
				"{\"cicloId\":" + cicloId + ",\"secciones\":" + secciones + ",\"preguntas\":[" + preguntas + "]}");
	}

	private String listar(Escenario e) throws Exception {
		return como(e.ana(), get("/api/v1/fases/" + e.fase31() + "/preguntas-cuestionario"), null)
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
	}

	private static <T> T campo(String lista, Long preguntaId, String campo) {
		List<T> valores = JsonPath.read(lista, "$[?(@.id == " + preguntaId + ")]." + campo);
		return valores.getFirst();
	}

	@Test
	void lasPreguntasNuevasVanAlFinalDeSuCicloYElListadoSaleEnOrden() throws Exception {
		Escenario e = armarEscenario();
		Long v1 = pregunta(e, e.ventas(), "Primera de ventas", null);
		Long c1 = pregunta(e, e.compras(), "Primera de compras", null);
		Long v2 = pregunta(e, e.ventas(), "Segunda de ventas", null);
		String lista = listar(e);
		assertThat((Integer) campo(lista, v1, "orden")).isEqualTo(1);
		assertThat((Integer) campo(lista, v2, "orden")).isEqualTo(2);
		assertThat((Integer) campo(lista, c1, "orden")).isEqualTo(1);
	}

	@Test
	void lasSeccionesSonDeUnCicloConNombreUnicoYUnaPreguntaVaEnUnaDeSuCiclo() throws Exception {
		Escenario e = armarEscenario();
		Long credito = id(crearSeccion(e, e.ventas(), "  Ventas a crédito ")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.nombre").value("Ventas a crédito"))
				.andExpect(jsonPath("$.orden").value(1)));
		crearSeccion(e, e.ventas(), "ventas a credito")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("ya hay una sección «Ventas a crédito»")));
		Long deCompras = id(crearSeccion(e, e.compras(), "Ventas a crédito").andExpect(status().isCreated()));
		crearSeccion(e, e.ventas(), "Cobranzas").andExpect(jsonPath("$.orden").value(2));

		Long p = pregunta(e, e.ventas(), "En su sección", credito);
		assertThat((Integer) campo(listar(e), p, "seccionId")).isEqualTo(credito.intValue());
		como(e.ana(), post("/api/v1/fases/" + e.fase31() + "/preguntas-cuestionario"),
				"{\"cicloId\":" + e.ventas() + ",\"texto\":\"Mal ubicada\",\"seccionId\":" + deCompras + "}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("seccionId")));
	}

	@Test
	void reordenarMueveEntreSeccionesSinCambiarElEstadoNiLaVersion() throws Exception {
		Escenario e = armarEscenario();
		Long seccion = id(crearSeccion(e, e.ventas(), "Facturación").andExpect(status().isCreated()));
		Long q1 = pregunta(e, e.ventas(), "Uno", null);
		Long q2 = pregunta(e, e.ventas(), "Dos", null);
		Long q3 = pregunta(e, e.ventas(), "Tres", null);
		String aprobada = como(e.bruno(), post("/api/v1/preguntas-cuestionario/" + q2 + "/aprobar"),
				"{\"version\":\"" + ((List<?>) JsonPath.read(listar(e), "$[?(@.id == " + q2 + ")].version")).getFirst() + "\"}")
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		String versionAprobada = JsonPath.read(aprobada, "$.version");

		ordenar(e, e.ventas(), List.of(seccion),
				"{\"id\":" + q3 + ",\"seccionId\":null},{\"id\":" + q1 + ",\"seccionId\":" + seccion + "},"
						+ "{\"id\":" + q2 + ",\"seccionId\":" + seccion + "}")
				.andExpect(status().isNoContent());

		String lista = listar(e);
		assertThat((Integer) campo(lista, q3, "orden")).isEqualTo(1);
		assertThat((Object) campo(lista, q3, "seccionId")).isNull();
		assertThat((Integer) campo(lista, q1, "orden")).isEqualTo(2);
		assertThat((Integer) campo(lista, q1, "seccionId")).isEqualTo(seccion.intValue());
		assertThat((Integer) campo(lista, q2, "orden")).isEqualTo(3);
		// Mover no es editar: sigue aprobada y con la misma versión, así que aprobarla o editarla no da conflicto.
		assertThat((String) campo(lista, q2, "estado")).isEqualTo("APROBADA");
		assertThat((String) campo(lista, q2, "version")).isEqualTo(versionAprobada);
		como(e.ana(), put("/api/v1/preguntas-cuestionario/" + q2), "{\"texto\":\"Dos\",\"version\":\"" + versionAprobada + "\"}")
				.andExpect(status().isOk());
	}

	@Test
	void unOrdenQueNoCoincideConElCicloEsUn409YNoCambiaNada() throws Exception {
		Escenario e = armarEscenario();
		Long seccion = id(crearSeccion(e, e.ventas(), "Facturación").andExpect(status().isCreated()));
		Long ajena = id(crearSeccion(e, e.compras(), "Pagos").andExpect(status().isCreated()));
		Long q1 = pregunta(e, e.ventas(), "Uno", null);
		Long q2 = pregunta(e, e.ventas(), "Dos", null);
		Long deCompras = pregunta(e, e.compras(), "De compras", null);

		// Falta una pregunta (alguien la agregó mientras tanto).
		ordenar(e, e.ventas(), List.of(seccion), "{\"id\":" + q2 + "}")
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Orden desactualizado"));
		// Una pregunta de otro ciclo.
		ordenar(e, e.ventas(), List.of(seccion), "{\"id\":" + q2 + "},{\"id\":" + q1 + "},{\"id\":" + deCompras + "}")
				.andExpect(status().isConflict());
		// Una sección de otro ciclo.
		ordenar(e, e.ventas(), List.of(seccion), "{\"id\":" + q2 + ",\"seccionId\":" + ajena + "},{\"id\":" + q1 + "}")
				.andExpect(status().isConflict());
		// Faltan las secciones.
		ordenar(e, e.ventas(), List.of(), "{\"id\":" + q2 + "},{\"id\":" + q1 + "}").andExpect(status().isConflict());

		String lista = listar(e);
		assertThat((Integer) campo(lista, q1, "orden")).isEqualTo(1);
		assertThat((Integer) campo(lista, q2, "orden")).isEqualTo(2);
	}

	@Test
	void conLa31RevisadaNoSeReordenaNiSeTocanLasSecciones() throws Exception {
		Escenario e = armarEscenario();
		Long seccion = id(crearSeccion(e, e.ventas(), "Facturación").andExpect(status().isCreated()));
		Long q1 = pregunta(e, e.ventas(), "Uno", null);
		jdbcTemplate.update("UPDATE fase SET estado = 'REVISADO' WHERE id = ?", e.fase31());

		ordenar(e, e.ventas(), List.of(seccion), "{\"id\":" + q1 + "}").andExpect(status().isConflict());
		crearSeccion(e, e.ventas(), "Otra").andExpect(status().isConflict());
		como(e.ana(), delete("/api/v1/secciones-cuestionario/" + seccion), null).andExpect(status().isConflict());
	}

	@Test
	void borrarUnaSeccionDejaSusPreguntasSinSeccionYConSuRevision() throws Exception {
		Escenario e = armarEscenario();
		Long seccion = id(crearSeccion(e, e.ventas(), "Facturación").andExpect(status().isCreated()));
		Long q = pregunta(e, e.ventas(), "En la sección", seccion);
		String version = ((List<?>) JsonPath.read(listar(e), "$[?(@.id == " + q + ")].version")).getFirst().toString();
		como(e.bruno(), post("/api/v1/preguntas-cuestionario/" + q + "/aprobar"), "{\"version\":\"" + version + "\"}")
				.andExpect(status().isOk());

		como(e.ana(), delete("/api/v1/secciones-cuestionario/" + seccion), null).andExpect(status().isNoContent());

		String lista = listar(e);
		assertThat((Object) campo(lista, q, "seccionId")).isNull();
		assertThat((String) campo(lista, q, "estado")).isEqualTo("APROBADA");
		como(e.ana(), get("/api/v1/fases/" + e.fase31() + "/secciones-cuestionario"), null)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(0));
	}

	@Test
	void renombrarCompruebaLaVersionYQuedaEnLaBitacora() throws Exception {
		Escenario e = armarEscenario();
		String creada = crearSeccion(e, e.ventas(), "Facturacion").andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		Long seccion = ((Number) JsonPath.read(creada, "$.id")).longValue();
		String version = JsonPath.read(creada, "$.version");
		como(e.ana(), put("/api/v1/secciones-cuestionario/" + seccion),
				"{\"nombre\":\"Facturación\",\"version\":\"" + version + "\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nombre").value("Facturación"));
		como(e.ana(), put("/api/v1/secciones-cuestionario/" + seccion),
				"{\"nombre\":\"Otra cosa\",\"version\":\"" + version + "\"}")
				.andExpect(status().isConflict());

		Long proyecto = faseRepository.findById(e.fase31()).orElseThrow().getProyectoId();
		String bitacora = como(e.ana(), get("/api/v1/proyectos/" + proyecto + "/actividad?size=50"), null)
				.andReturn().getResponse().getContentAsString();
		assertThat(bitacora).contains("SECCION_CREADA").contains("SECCION_RENOMBRADA");
	}

	@Test
	void elAdministradorQueNoEsMiembroLeePeroNoEscribe() throws Exception {
		Escenario e = armarEscenario();
		String admin = token(crearUsuario("Admin", RolSistema.ADMINISTRADOR));
		como(admin, get("/api/v1/fases/" + e.fase31() + "/secciones-cuestionario"), null).andExpect(status().isOk());
		como(admin, post("/api/v1/fases/" + e.fase31() + "/secciones-cuestionario"),
				"{\"cicloId\":" + e.ventas() + ",\"nombre\":\"Intrusa\"}")
				.andExpect(status().isForbidden());
		como(admin, put("/api/v1/fases/" + e.fase31() + "/preguntas-cuestionario/orden"),
				"{\"cicloId\":" + e.ventas() + ",\"secciones\":[],\"preguntas\":[]}")
				.andExpect(status().isForbidden());
	}
}
