package bo.edu.ucb.saducb.modules.riesgo;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.riesgo.entity.Materialidad;
import bo.edu.ucb.saducb.modules.riesgo.repository.MaterialidadRepository;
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
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class MaterialidadControllerTest {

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
	private MaterialidadRepository materialidadRepository;

	private Usuario crearUsuario() {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Materialidad");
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

	/** Crea proyecto + devuelve [token, faseId de la 4.1, proyectoId]. */
	private record Escenario(String token, Long faseId, Long proyectoId) {
	}

	private Escenario armarEscenario() throws Exception {
		Usuario usuario = crearUsuario();
		String token = token(usuario.getEmail());
		String crearJson = """
				{"nombre":"Auditoria %s","razonSocial":"Empresa","fechaInicio":"2026-01-01",\
				"fechaFin":"2026-06-30","horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-1","rolCreador":"SENIOR","miembros":[]}"""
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
		// orden 7 = codigo "4.1" (Cálculo de materialidad), índice 6 de la lista ordenada.
		return new Escenario(token, fases.get(6).getId(), proyectoId);
	}

	// GET antes del primer PUT devuelve 200 con campos en null (no 404) — mismo criterio que el resto de los formularios.
	@Test
	void materialidadVaciaAntesDeGuardar() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/materialidad").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.empresaPie").value(false))
				.andExpect(jsonPath("$.valorBase").doesNotExist())
				.andExpect(jsonPath("$.valorCalculado").doesNotExist());
	}

	// Contra el ejemplo numérico real del Excel de la cátedra: valorCalculado/materialidadCriterioMin-Max/
	// valorDesempenoCalculado se calculan en el server; valorRedondeado/valorDesempenoRedondeado son
	// entrada manual del auditor y se guardan tal cual se mandan.
	@Test
	void guardarCalculaMaterialidadGlobalYDesempeno() throws Exception {
		Escenario e = armarEscenario();
		String body = """
				{"empresaPie":false,"puntoReferencia":"Utilidad antes de impuestos","valorBase":296266.00,\
				"rangoPieMin":3.00,"rangoPieMax":10.00,"porcentajeSeleccionado":0.05,"valorRedondeado":15000.00,\
				"porcentajeDesempeno":0.75,"valorDesempenoRedondeado":11300.00}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/materialidad")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.valorCalculado").value(14813.30))
				.andExpect(jsonPath("$.materialidadCriterioMin").value(8887.98))
				.andExpect(jsonPath("$.materialidadCriterioMax").value(29626.60))
				.andExpect(jsonPath("$.valorRedondeado").value(15000.00))
				.andExpect(jsonPath("$.valorDesempenoCalculado").value(11250.00))
				.andExpect(jsonPath("$.valorDesempenoRedondeado").value(11300.00));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/materialidad").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.valorDesempenoCalculado").value(11250.00));
	}

	// Bug reportado desde el frontend (2026-09-09): porcentaje_seleccionado/porcentaje_desempeno son
	// fracciones (0.015 = 1,5 %) pero las columnas eran NUMERIC(5,2) — con scale = 2 solo se puede
	// representar un porcentaje entero, así que 1,5 % se guardaba como 0.02 (2 %). Se relee con GET
	// (no con la respuesta del PUT) porque la respuesta del PUT hace eco de la entidad en memoria, que
	// nunca estuvo truncada — el bug solo era visible en lo persistido.
	@Test
	void porcentajesFraccionariosNoSeTruncanAlPersistir() throws Exception {
		Escenario e = armarEscenario();
		String body = """
				{"empresaPie":false,"valorBase":48750000.00,"porcentajeSeleccionado":0.015,\
				"valorRedondeado":731250.00,"porcentajeDesempeno":0.0075}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/materialidad")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content(body));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/materialidad").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.porcentajeSeleccionado").value(0.015))
				.andExpect(jsonPath("$.porcentajeDesempeno").value(0.0075))
				// valorCalculado debe ser consistente con el porcentaje persistido (1,5 % de 48.750.000),
				// no con el 2 % que el bug guardaba — de lo contrario el registro queda contradictorio.
				.andExpect(jsonPath("$.valorCalculado").value(731250.00))
				.andExpect(jsonPath("$.valorDesempenoCalculado").value(5484.38));
	}

	// Un usuario ajeno al proyecto no puede ver el cálculo de materialidad — 403.
	@Test
	void noMiembroRecibe403() throws Exception {
		Escenario e = armarEscenario();
		Usuario ajeno = crearUsuario();
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/materialidad").header("Authorization", "Bearer " + token(ajeno.getEmail())))
				.andExpect(status().isForbidden());
	}

	// Con la fase 4.1 ya APROBADO por un revisor real, el PUT de materialidad queda bloqueado — 409.
	@Test
	void putSobreFaseAprobadaDevuelve409() throws Exception {
		Escenario e = armarEscenario();
		Usuario revisor = crearUsuario();
		String agregarJson = """
				{"usuarioId":%d,"rol":"GERENTE"}""".formatted(revisor.getId());
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/miembros")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content(agregarJson));
		String tokenRevisor = token(revisor.getEmail());

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar").header("Authorization", "Bearer " + e.token()));
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/aprobar").header("Authorization", "Bearer " + tokenRevisor));

		String body = """
				{"empresaPie":false,"valorBase":100.00,"porcentajeSeleccionado":0.05}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/materialidad")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isConflict());
	}

	// @Version sobre actualizado_en detecta ediciones concurrentes de materialidad, igual que en los formularios de Sprint 4.
	@Test
	void bloqueoOptimistaRechazaLaSegundaEscrituraConcurrente() throws Exception {
		Escenario e = armarEscenario();
		String body = """
				{"empresaPie":false,"valorBase":100.00,"porcentajeSeleccionado":0.05}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/materialidad")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content(body));

		Materialidad copiaA = materialidadRepository.findByFaseId(e.faseId()).orElseThrow();
		Materialidad copiaB = materialidadRepository.findByFaseId(e.faseId()).orElseThrow();

		copiaA.setPuntoReferencia("Editado por A");
		materialidadRepository.save(copiaA);

		copiaB.setPuntoReferencia("Editado por B (stale)");
		assertThrows(OptimisticLockingFailureException.class, () -> materialidadRepository.save(copiaB));
	}

	// Bloqueo optimista de punta a punta (2026-09-16): el PUT lleva la versión con la que se abrió el formulario.
	// Con la que devolvió el último guardado funciona (la releída desde la fila, no la del reloj de la JVM); con
	// una vieja —alguien guardó mientras tanto— da 409 y no escribe nada.
	@Test
	void versionDesactualizadaDaConflictoYNoAlteraLosDatos() throws Exception {
		Escenario e = armarEscenario();
		String primera = mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/materialidad")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"empresaPie":false,"puntoReferencia":"Ingresos","valorBase":100.00,"version":null}"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.version").isNotEmpty())
				.andReturn()
				.getResponse()
				.getContentAsString();
		String versionVieja = JsonPath.read(primera, "$.version");

		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/materialidad")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"empresaPie":false,"puntoReferencia":"Utilidad","valorBase":200.00,"version":"%s"}"""
								.formatted(versionVieja)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.version").value(org.hamcrest.Matchers.not(versionVieja)));

		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/materialidad")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"empresaPie":true,"puntoReferencia":"Deberia ser rechazado","valorBase":1.00,"version":"%s"}"""
								.formatted(versionVieja)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Conflicto de edición"));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/materialidad").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.puntoReferencia").value("Utilidad"))
				.andExpect(jsonPath("$.valorBase").value(200.00));
	}
}
