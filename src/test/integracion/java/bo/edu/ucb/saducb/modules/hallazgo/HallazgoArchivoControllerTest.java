package bo.edu.ucb.saducb.modules.hallazgo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Los archivos de los hallazgos (V65, pedido P6 de la presentación del 2026-10-13): subir uno nuevo, vincular uno de
 * una sub-fase (que se ve en su versión vigente), quitarlos, y lo que no se puede (otro proyecto, otro hallazgo, un
 * hallazgo rechazado). Borrar el proyecto con archivos vinculados sigue funcionando.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class HallazgoArchivoControllerTest {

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

	/** Ana creó el proyecto (SENIOR); Bruno es GERENTE. */
	private record Escenario(Long proyectoId, Map<String, Long> fases, String ana, String bruno) {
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

	private static Long id(ResultActions r) throws Exception {
		return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	private Escenario armarEscenario() throws Exception {
		String ana = token(crearUsuario("Ana Quispe", RolSistema.USUARIO));
		Long proyectoId = id(como(ana, post("/api/v1/proyectos"), """
				{"nombre":"Auditoria %s","razonSocial":"Embotelladora del Sur S.A.","fechaInicio":"2026-11-01",\
				"fechaFin":"2027-06-30","horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-2","rolCreador":"SENIOR","miembros":[]}"""
				.formatted(UUID.randomUUID())).andExpect(status().isCreated()));
		Usuario bruno = crearUsuario("Bruno Gerente", RolSistema.USUARIO);
		como(ana, post("/api/v1/proyectos/" + proyectoId + "/miembros"),
				"{\"usuarioId\":%d,\"rol\":\"GERENTE\"}".formatted(bruno.getId())).andExpect(status().isCreated());
		Map<String, Long> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId).stream()
				.collect(Collectors.toMap(Fase::getCodigo, Fase::getId));
		return new Escenario(proyectoId, fases, ana, token(bruno));
	}

	private Long hallazgo(Escenario e, String condicion) throws Exception {
		return id(como(e.ana(), post("/api/v1/proyectos/" + e.proyectoId() + "/hallazgos"),
				"{\"condicion\":\"" + condicion + "\"}").andExpect(status().isCreated()));
	}

	private static MockMultipartFile pdf(String nombre) {
		return new MockMultipartFile("archivo", nombre, "application/pdf", ("contenido " + nombre).getBytes());
	}

	/** Un archivo de respaldo en una sub-fase. */
	private Long enFase(Escenario e, String codigo, String nombre) throws Exception {
		return id(mockMvc.perform(multipart("/api/v1/evidencias").file(pdf(nombre))
						.param("faseId", e.fases().get(codigo).toString())
						.param("contexto", "OTRO")
						.header("Authorization", "Bearer " + e.ana()))
				.andExpect(status().isCreated()));
	}

	private ResultActions subirAHallazgo(Escenario e, Long hallazgoId, String nombre) throws Exception {
		return mockMvc.perform(multipart("/api/v1/hallazgos/" + hallazgoId + "/archivos").file(pdf(nombre))
				.header("Authorization", "Bearer " + e.ana()));
	}

	private ResultActions vincular(Escenario e, Long hallazgoId, Long evidenciaId) throws Exception {
		return como(e.ana(), post("/api/v1/hallazgos/" + hallazgoId + "/vinculos"), "{\"evidenciaId\":" + evidenciaId + "}");
	}

	private String archivosDe(Escenario e, Long hallazgoId) throws Exception {
		String lista = como(e.ana(), get("/api/v1/proyectos/" + e.proyectoId() + "/hallazgos"), null)
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		List<Object> archivos = JsonPath.read(lista, "$[?(@.id == " + hallazgoId + ")].archivos[*]");
		return JsonPath.parse(archivos).jsonString();
	}

	@Test
	void seSubeUnoNuevoYSeVinculaUnoDeUnaSubFaseSinRepetirlo() throws Exception {
		Escenario e = armarEscenario();
		Long h = hallazgo(e, "Las facturas no se numeran.");
		subirAHallazgo(e, h, "foto-factura.pdf")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].propio").value(true))
				.andExpect(jsonPath("$[0].faseCodigo").doesNotExist());
		Long deLa11 = enFase(e, "1.1", "acta-directorio.pdf");
		vincular(e, h, deLa11)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[1].nombreArchivo").value("acta-directorio.pdf"))
				.andExpect(jsonPath("$[1].faseCodigo").value("1.1"))
				.andExpect(jsonPath("$[1].propio").value(false));
		vincular(e, h, deLa11).andExpect(jsonPath("$.length()").value(2));
		// Lo de un hallazgo no aparece en las listas de una sub-fase.
		como(e.ana(), get("/api/v1/proyectos/" + e.proyectoId() + "/evidencias?faseId=" + e.fases().get("1.1")), null)
				.andExpect(jsonPath("$.length()").value(1));
		assertThat(jdbcTemplate.queryForList(
						"SELECT tipo FROM actividad_proyecto WHERE proyecto_id = ? AND tipo LIKE 'HALLAZGO_ARCHIVO%' ORDER BY id",
						String.class, e.proyectoId()))
				.containsExactly("HALLAZGO_ARCHIVO_AGREGADO", "HALLAZGO_ARCHIVO_AGREGADO");
	}

	/** El vínculo sigue la cadena de versiones (V38): la nueva, la anterior si se borra la vigente, nada si no queda. */
	@Test
	void unVinculadoSeVeEnSuVersionVigente() throws Exception {
		Escenario e = armarEscenario();
		Long h = hallazgo(e, "Las facturas no se numeran.");
		Long original = enFase(e, "1.1", "acta.pdf");
		vincular(e, h, original).andExpect(status().isOk());

		Long v2 = id(mockMvc.perform(multipart("/api/v1/evidencias/" + original + "/versiones").file(pdf("acta-v2.pdf"))
						.header("Authorization", "Bearer " + e.ana()))
				.andExpect(status().isCreated()));
		assertThat(archivosDe(e, h)).contains("\"evidenciaId\":" + v2).contains("acta-v2.pdf");

		como(e.ana(), delete("/api/v1/evidencias/" + v2), null).andExpect(status().isNoContent());
		assertThat(archivosDe(e, h)).contains("\"evidenciaId\":" + original).doesNotContain("acta-v2.pdf");

		como(e.ana(), delete("/api/v1/evidencias/" + original), null).andExpect(status().isNoContent());
		assertThat(archivosDe(e, h)).isEqualTo("[]");
	}

	@Test
	void loQueNoSeVincula() throws Exception {
		Escenario e = armarEscenario();
		Escenario otro = armarEscenario();
		Long h = hallazgo(e, "Uno");
		Long h2 = hallazgo(e, "Dos");
		Long ajeno = enFase(otro, "1.1", "ajeno.pdf");
		vincular(e, h, ajeno).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value("evidenciaId: el archivo no es de este proyecto"));
		String subido = subirAHallazgo(e, h2, "de-otro.pdf").andReturn().getResponse().getContentAsString();
		Long deOtroHallazgo = ((Number) JsonPath.read(subido, "$[0].evidenciaId")).longValue();
		vincular(e, h, deOtroHallazgo).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value("evidenciaId: es un archivo de otro hallazgo"));
		vincular(e, h, 999_999_999L).andExpect(status().isNotFound());
		// Una versión nueva de un archivo de hallazgo: no (no tiene sub-fase); se quita y se sube otro.
		mockMvc.perform(multipart("/api/v1/evidencias/" + deOtroHallazgo + "/versiones").file(pdf("v2.pdf"))
						.header("Authorization", "Bearer " + e.ana()))
				.andExpect(status().isConflict());
	}

	@Test
	void quitarYBorrarElHallazgo() throws Exception {
		Escenario e = armarEscenario();
		Long h = hallazgo(e, "Las facturas no se numeran.");
		String subido = subirAHallazgo(e, h, "propio.pdf").andReturn().getResponse().getContentAsString();
		Long propio = ((Number) JsonPath.read(subido, "$[0].evidenciaId")).longValue();
		Long deLa11 = enFase(e, "1.1", "acta.pdf");
		vincular(e, h, deLa11).andExpect(status().isOk());

		// Quitar el vinculado solo lo desvincula; el propio se borra. Cualquier miembro (Bruno no los subió).
		como(e.bruno(), delete("/api/v1/hallazgos/" + h + "/archivos/" + deLa11), null).andExpect(status().isNoContent());
		assertThat(jdbcTemplate.queryForObject("SELECT eliminado_en IS NULL FROM evidencia WHERE id = ?", Boolean.class, deLa11))
				.isTrue();
		como(e.bruno(), delete("/api/v1/hallazgos/" + h + "/archivos/" + propio), null).andExpect(status().isNoContent());
		assertThat(jdbcTemplate.queryForObject("SELECT eliminado_en IS NULL FROM evidencia WHERE id = ?", Boolean.class, propio))
				.isFalse();
		como(e.bruno(), delete("/api/v1/hallazgos/" + h + "/archivos/" + propio), null).andExpect(status().isNotFound());

		// Borrar el hallazgo borra los suyos y desvincula los de las sub-fases.
		String otro = subirAHallazgo(e, h, "otro.pdf").andReturn().getResponse().getContentAsString();
		Long otroPropio = ((Number) JsonPath.read(otro, "$[0].evidenciaId")).longValue();
		vincular(e, h, deLa11).andExpect(status().isOk());
		como(e.ana(), delete("/api/v1/hallazgos/" + h), null).andExpect(status().isNoContent());
		assertThat(jdbcTemplate.queryForObject("SELECT eliminado_en IS NULL FROM evidencia WHERE id = ?", Boolean.class, otroPropio))
				.isFalse();
		assertThat(jdbcTemplate.queryForObject("SELECT eliminado_en IS NULL FROM evidencia WHERE id = ?", Boolean.class, deLa11))
				.isTrue();
	}

	@Test
	void enUnRechazadoNoSeTocanLosArchivosYElProyectoSeBorraIgual() throws Exception {
		Escenario e = armarEscenario();
		Long h = hallazgo(e, "Las facturas no se numeran.");
		Long deLa11 = enFase(e, "1.1", "acta.pdf");
		vincular(e, h, deLa11).andExpect(status().isOk());
		String version = JsonPath.read(como(e.ana(), get("/api/v1/proyectos/" + e.proyectoId() + "/hallazgos"), null)
				.andReturn().getResponse().getContentAsString(), "$[0].version");
		como(e.bruno(), post("/api/v1/hallazgos/" + h + "/rechazar"),
				"{\"motivo\":\"No aplica\",\"version\":\"" + version + "\"}").andExpect(status().isOk());
		subirAHallazgo(e, h, "tarde.pdf").andExpect(status().isConflict());
		vincular(e, h, deLa11).andExpect(status().isConflict());
		como(e.ana(), delete("/api/v1/hallazgos/" + h + "/archivos/" + deLa11), null)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Hallazgo rechazado"));

		String admin = token(crearUsuario("Admin", RolSistema.ADMINISTRADOR));
		como(admin, delete("/api/v1/proyectos/" + e.proyectoId()), null).andExpect(status().isNoContent());
		assertThat(jdbcTemplate.queryForObject("SELECT COUNT(*) FROM hallazgo_evidencia WHERE hallazgo_id = ?", Long.class, h))
				.isZero();
	}
}
