package bo.edu.ucb.saducb.modules.conocimiento;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import static org.junit.jupiter.api.Assertions.assertThrows;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.modules.conocimiento.entity.EntornoExterno;
import bo.edu.ucb.saducb.modules.conocimiento.repository.EntornoExternoRepository;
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
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ConocimientoControllerTest {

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
	private EntornoExternoRepository entornoExternoRepository;

	private Usuario crearUsuario() {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Conocimiento");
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

	/** Crea proyecto + devuelve [token, faseId de la 1.1]. */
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
		return new Escenario(token, fases.get(0).getId(), proyectoId);
	}

	// El formulario de entorno externo no se siembra junto con la fase — GET antes del primer PUT devuelve 200 con campos vacíos, no 404.
	@Test
	void entornoExternoVacioAntesDeGuardar() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/entorno-externo").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.sectorEconomico").doesNotExist())
				.andExpect(jsonPath("$.competidores.length()").value(0));
	}

	// El PUT reemplaza la lista completa de competidores (borra e inserta), no la mezcla con la anterior —
	// un segundo PUT con una lista más chica hace desaparecer los competidores que no vinieron esta vez.
	@Test
	void guardarYReemplazarCompetidores() throws Exception {
		Escenario e = armarEscenario();
		String body1 = """
				{"sectorEconomico":"Retail","marcoRegulatorioEspecifico":"Ley de comercio",\
				"factoresEconomicosActuales":"Inflacion moderada",\
				"competidores":[{"razonSocial":"Competidor A","orden":1},{"razonSocial":"Competidor B","orden":2}]}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/entorno-externo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body1))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.competidores.length()").value(2));

		String body2 = """
				{"sectorEconomico":"Retail","marcoRegulatorioEspecifico":"Ley de comercio",\
				"factoresEconomicosActuales":"Inflacion moderada","competidores":[{"razonSocial":"Competidor C","orden":1}]}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/entorno-externo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body2))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.competidores.length()").value(1))
				.andExpect(jsonPath("$.competidores[0].razonSocial").value("Competidor C"));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/entorno-externo").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.competidores.length()").value(1));
	}

	// Caso simple sin lista hija: guardar naturaleza de la entidad y releerla devuelve los mismos datos.
	@Test
	void naturalezaEntidadGuardaYLee() throws Exception {
		Escenario e = armarEscenario();
		String body = """
				{"actividadPrincipal":"Venta al por menor","estructuraPropiedad":"Sociedad Anonima",\
				"principalesClientes":"Consumidor final"}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/naturaleza-entidad")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.actividadPrincipal").value("Venta al por menor"));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/naturaleza-entidad").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.estructuraPropiedad").value("Sociedad Anonima"));
	}

	// Un usuario ajeno al proyecto no puede ver el contenido de sus fases — 403.
	@Test
	void noMiembroRecibe403() throws Exception {
		Escenario e = armarEscenario();
		Usuario ajeno = crearUsuario();
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/entorno-externo").header("Authorization", "Bearer " + token(ajeno.getEmail())))
				.andExpect(status().isForbidden());
	}

	// Una vez que un revisor real aprueba la fase, el contenido queda bloqueado — PUT devuelve 409 (regla 4 de HANDOFF.md §6).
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
				{"actividadPrincipal":"x","estructuraPropiedad":"y","principalesClientes":"z"}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/naturaleza-entidad")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isConflict());
	}

	// @Version sobre actualizado_en detecta ediciones concurrentes: si dos copias cargadas antes de guardar
	// se guardan una tras otra, la segunda (con datos ya obsoletos) explota con OptimisticLockingFailureException.
	@Test
	void bloqueoOptimistaRechazaLaSegundaEscrituraConcurrente() throws Exception {
		Escenario e = armarEscenario();
		String body = """
				{"sectorEconomico":"Retail","marcoRegulatorioEspecifico":null,"factoresEconomicosActuales":null,"competidores":[]}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/entorno-externo")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content(body));

		EntornoExterno copiaA = entornoExternoRepository.findByFaseId(e.faseId()).orElseThrow();
		EntornoExterno copiaB = entornoExternoRepository.findByFaseId(e.faseId()).orElseThrow();

		copiaA.setSectorEconomico("Editado por A");
		entornoExternoRepository.save(copiaA);

		copiaB.setSectorEconomico("Editado por B (stale)");
		assertThrows(OptimisticLockingFailureException.class, () -> entornoExternoRepository.save(copiaB));
	}
}
