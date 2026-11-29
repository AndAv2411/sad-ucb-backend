package bo.edu.ucb.saducb.modules.riesgo;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.riesgo.entity.Riesgo;
import bo.edu.ucb.saducb.modules.riesgo.repository.RiesgoRepository;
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
class RiesgoControllerTest {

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
	private RiesgoRepository riesgoRepository;

	private Usuario crearUsuario() {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Riesgo");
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

	/** Crea proyecto + devuelve [token, faseId de la 4.3, proyectoId]. */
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
		// orden 9 = codigo "4.3" (Evaluación de riesgos), índice 8 de la lista ordenada.
		return new Escenario(token, fases.get(8).getId(), proyectoId);
	}

	private String crearRiesgoJson(int impacto, int probabilidad) {
		return """
				{"descripcion":"Riesgo de prueba","manejoRiesgo":"MITIGAR",\
				"impacto":%d,"probabilidad":%d,"estrategiaControl":"Revision periodica","comentarios":null,\
				"referenciaNia":"NIA 315"}""".formatted(impacto, probabilidad);
	}

	private String crearRiesgoJson(int impacto, int probabilidad, String riesgoControl, String riesgoDeteccion) {
		return """
				{"descripcion":"Riesgo de prueba","manejoRiesgo":"MITIGAR",\
				"impacto":%d,"probabilidad":%d,"estrategiaControl":"Revision periodica","comentarios":null,\
				"referenciaNia":"NIA 315","riesgoControl":"%s","riesgoDeteccion":%s}"""
				.formatted(impacto, probabilidad, riesgoControl,
						riesgoDeteccion == null ? "null" : "\"" + riesgoDeteccion + "\"");
	}

	// Modelo de riesgo de auditoría (2026-09-17): el inherente sale de impacto x probabilidad (5x3 = 15 → ALTO),
	// el de control lo manda el auditor, y el de incorrección material lo deriva el servidor.
	@Test
	void crearRiesgoDerivaInherenteEIncorreccionMaterial() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(5, 3, "MODERADO", "BAJO")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.riesgoInherente").value("ALTO"))
				.andExpect(jsonPath("$.riesgoControl").value("MODERADO"))
				.andExpect(jsonPath("$.riesgoIncorreccionMaterial").value("ALTO"))
				.andExpect(jsonPath("$.riesgoDeteccion").value("BAJO"));
	}

	// Un riesgo cargado antes de que existiera el modelo (o anotado sin valorar) sigue funcionando: los niveles
	// llegan vacíos en vez de inventados. Es lo que prueba que la migración V19 no rompió lo que ya estaba.
	@Test
	void riesgoSinValorarDevuelveNivelesNulos() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(2, 2)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.riesgoInherente").value("BAJO"))
				.andExpect(jsonPath("$.riesgoControl").doesNotExist())
				.andExpect(jsonPath("$.riesgoIncorreccionMaterial").doesNotExist())
				.andExpect(jsonPath("$.riesgoDeteccion").doesNotExist());
	}

	// Bajar el riesgo de control recalcula el de incorrección material en el acto: es derivado, no guardado.
	@Test
	void cambiarElRiesgoDeControlRecalculaElDerivado() throws Exception {
		Escenario e = armarEscenario();
		String creado = mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(5, 3, "ALTO", "BAJO")))
				.andExpect(jsonPath("$.riesgoIncorreccionMaterial").value("ALTO"))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long riesgoId = ((Number) JsonPath.read(creado, "$.id")).longValue();

		mockMvc.perform(put("/api/v1/riesgos/" + riesgoId)
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(5, 3, "BAJO", "MODERADO")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.riesgoIncorreccionMaterial").value("MODERADO"));
	}

	// El auditor puede apartarse de la sugerencia: con incorrección material ALTA el sistema sugiere detección BAJA,
	// pero si manda ALTA se guarda ALTA. El sistema sugiere, no decide.
	@Test
	void elRiesgoDeDeteccionSeGuardaAunqueSeAparteDeLaSugerencia() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(5, 5, "ALTO", "ALTO")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.riesgoIncorreccionMaterial").value("ALTO"))
				.andExpect(jsonPath("$.riesgoDeteccion").value("ALTO"));
	}

	// El vocabulario se valida en el borde HTTP: "MEDIO" no existe (es ALTO/MODERADO/BAJO).
	@Test
	void nivelDeRiesgoInvalidoDevuelve400() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(3, 3, "MEDIO", null)))
				.andExpect(status().isBadRequest());
	}

	// La lista de riesgos de una fase recién creada está vacía — no hay seeding de riesgos como con las fases.
	@Test
	void listaVaciaAntesDeCrear() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/riesgos").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(0));
	}

	// puntuacion es una columna GENERATED ALWAYS de Postgres (impacto*probabilidad) — nunca se manda en el
	// request, pero Hibernate la repuebla sola tras el flush y la respuesta la trae calculada.
	@Test
	void crearRiesgoCalculaPuntuacionGenerada() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(4, 3)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.impacto").value(4))
				.andExpect(jsonPath("$.probabilidad").value(3))
				.andExpect(jsonPath("$.puntuacion").value(12))
				.andExpect(jsonPath("$.sugeridoPorIa").value(false));
	}

	// Editar impacto/probabilidad de un riesgo existente recalcula puntuacion también en el PUT, no solo al crear.
	@Test
	void actualizarRiesgoRecalculaPuntuacion() throws Exception {
		Escenario e = armarEscenario();
		String response = mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(2, 2)))
				.andExpect(jsonPath("$.puntuacion").value(4))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long riesgoId = ((Number) JsonPath.read(response, "$.id")).longValue();

		mockMvc.perform(put("/api/v1/riesgos/" + riesgoId)
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(5, 5)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.puntuacion").value(25));
	}

	// V54: lo aceptado de una sugerencia sin respaldo normativo queda marcado. Solo al crear y con sugeridoPorIa; editar
	// no lo cambia, y sin sugeridoPorIa se ignora (un riesgo propio no tiene de qué no tener respaldo).
	@Test
	void sinRespaldoNormativoSeFijaAlCrearUnoSugeridoYNoCambiaAlEditar() throws Exception {
		Escenario e = armarEscenario();
		String sugerido = crearRiesgoJson(3, 3).replace("}", ",\"sugeridoPorIa\":true,\"justificacionAceptacion\":"
				+ "\"El cuestionario lo confirma.\",\"sinRespaldoNormativo\":true}");
		String response = mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(sugerido))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.sinRespaldoNormativo").value(true))
				.andReturn().getResponse().getContentAsString();
		Long riesgoId = ((Number) JsonPath.read(response, "$.id")).longValue();
		mockMvc.perform(put("/api/v1/riesgos/" + riesgoId)
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(4, 4).replace("}", ",\"sinRespaldoNormativo\":false}")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.sinRespaldoNormativo").value(true));

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(2, 2).replace("}", ",\"sinRespaldoNormativo\":true}")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.sinRespaldoNormativo").value(false));

		// En la bitácora del proyecto (V59) queda solo lo aceptado de la IA, con su justificación.
		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/actividad?grupo=IA")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].tipo").value("SUGERENCIA_IA_ACEPTADA"))
				.andExpect(jsonPath("$.content[0].detalle.que").value("RIESGO"))
				.andExpect(jsonPath("$.content[0].detalle.justificacion").value("El cuestionario lo confirma."))
				.andExpect(jsonPath("$.content[0].detalle.sinRespaldo").value(true));
	}

	// Aceptar una sugerencia de la IA es el alta normal con sugeridoPorIa=true. La marca es de procedencia, no de
	// aceptación: editar el riesgo después —aun mandando false— no la borra (trazabilidad pedagógica, HANDOFF §7).
	@Test
	void unaSugerenciaAceptadaConservaLaMarcaDeIaAunqueSeEdite() throws Exception {
		Escenario e = armarEscenario();
		String conMarca = crearRiesgoJson(3, 3)
				.replace("}", ",\"sugeridoPorIa\":true,\"justificacionAceptacion\":\"El cuestionario lo confirma.\"}");
		String response = mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(conMarca))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.sugeridoPorIa").value(true))
				.andExpect(jsonPath("$.justificacionAceptacion").value("El cuestionario lo confirma."))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long riesgoId = ((Number) JsonPath.read(response, "$.id")).longValue();

		// Sin justificación en el PUT: queda la que tenía.
		mockMvc.perform(put("/api/v1/riesgos/" + riesgoId)
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(4, 4).replace("}", ",\"sugeridoPorIa\":false}")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.sugeridoPorIa").value(true))
				.andExpect(jsonPath("$.justificacionAceptacion").value("El cuestionario lo confirma."));

		// Con una nueva, se corrige.
		mockMvc.perform(put("/api/v1/riesgos/" + riesgoId)
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(4, 4).replace("}", ",\"justificacionAceptacion\":\"  Coincide con 3.1.  \"}")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.justificacionAceptacion").value("Coincide con 3.1."));
	}

	// Pedido del usuario (2026-09-28): aceptar una sugerencia de la IA exige decir por qué. Sin justificación, o con
	// una que no dice nada ("ok"), es un 400 que nombra el campo, y no se guarda nada.
	@Test
	void aceptarUnaSugerenciaSinJustificarlaDevuelve400() throws Exception {
		Escenario e = armarEscenario();
		for (String extra : List.of(",\"sugeridoPorIa\":true", ",\"sugeridoPorIa\":true,\"justificacionAceptacion\":\"ok\"")) {
			mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
							.header("Authorization", "Bearer " + e.token())
							.contentType(MediaType.APPLICATION_JSON)
							.content(crearRiesgoJson(3, 3).replace("}", extra + "}")))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.startsWith("justificacionAceptacion:")));
		}
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/riesgos").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.length()").value(0));
	}

	// Un riesgo cargado a mano no tiene nada que justificar: si viene el campo, se ignora.
	@Test
	void unRiesgoAManoIgnoraLaJustificacion() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(3, 3).replace("}", ",\"justificacionAceptacion\":\"No corresponde acá.\"}")))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.justificacionAceptacion").value(org.hamcrest.Matchers.nullValue()));
	}

	// Sin la marca, un riesgo es del estudiante: el alta de siempre no cambia.
	@Test
	void unRiesgoCargadoAManoNoLlevaLaMarca() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(3, 3)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.sugeridoPorIa").value(false));
	}

	// Sin servicio de IA configurado (este test corre sin URL), la consulta es un 503 y no un 500: la IA es un
	// asistente opcional. Si no hay normas incorporadas, antes que eso responde 409; cualquiera de los dos dice
	// "no se puede ahora" sin romper nada.
	@Test
	void sugerenciasSinIaConfiguradaNoRevientan() throws Exception {
		Escenario e = armarEscenario();
		int estado = mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos/sugerencias-ia")
						.header("Authorization", "Bearer " + e.token()))
				.andReturn()
				.getResponse()
				.getStatus();
		org.assertj.core.api.Assertions.assertThat(estado).isIn(409, 503);
	}

	// Bloqueo optimista al editar (2026-09-16): el PUT lleva la versión que vino en el listado o en el último
	// guardado. Con la vigente funciona; con una vieja —alguien editó el riesgo mientras tanto— da 409 y no escribe.
	@Test
	void editarConVersionDesactualizadaDaConflictoYNoAlteraElRiesgo() throws Exception {
		Escenario e = armarEscenario();
		String creado = mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(2, 2)))
				.andExpect(jsonPath("$.version").isNotEmpty())
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long riesgoId = ((Number) JsonPath.read(creado, "$.id")).longValue();
		String versionVieja = JsonPath.read(creado, "$.version");

		mockMvc.perform(put("/api/v1/riesgos/" + riesgoId)
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(conVersion(crearRiesgoJson(4, 4), versionVieja)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.puntuacion").value(16))
				.andExpect(jsonPath("$.version").value(org.hamcrest.Matchers.not(versionVieja)));

		mockMvc.perform(put("/api/v1/riesgos/" + riesgoId)
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(conVersion(crearRiesgoJson(1, 1), versionVieja)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Conflicto de edición"));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/riesgos").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$[0].puntuacion").value(16));
	}

	private String conVersion(String json, String version) {
		return json.substring(0, json.lastIndexOf('}')) + ",\"version\":\"" + version + "\"}";
	}

	// DELETE saca el riesgo de la base de verdad — deja de aparecer en el listado de la fase.
	@Test
	void eliminarRiesgo() throws Exception {
		Escenario e = armarEscenario();
		String response = mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(1, 1)))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long riesgoId = ((Number) JsonPath.read(response, "$.id")).longValue();

		mockMvc.perform(delete("/api/v1/riesgos/" + riesgoId).header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/riesgos").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.length()").value(0));
	}

	// El mapa de calor siempre devuelve las 25 celdas de la grilla 5x5 (con conteo 0 donde no hay riesgos),
	// nunca solo las celdas que tienen datos — así el frontend puede pintar la grilla completa sin huecos.
	@Test
	void mapaCalorDevuelve25CeldasConConteos() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content(crearRiesgoJson(3, 3)));
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content(crearRiesgoJson(3, 3)));
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content(crearRiesgoJson(5, 5)));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/riesgos/mapa-calor").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(25))
				.andExpect(jsonPath("$[?(@.impacto==3 && @.probabilidad==3)].cantidadRiesgos").value(2))
				.andExpect(jsonPath("$[?(@.impacto==5 && @.probabilidad==5)].cantidadRiesgos").value(1))
				.andExpect(jsonPath("$[?(@.impacto==5 && @.probabilidad==5)].puntuacion").value(25))
				.andExpect(jsonPath("$[?(@.impacto==1 && @.probabilidad==1)].cantidadRiesgos").value(0));
	}

	// --- El riesgo se clasifica por ciclo del proyecto (V35, pedido de auditoría del 2026-09-30) -------------------

	private String riesgoDeCicloJson(Long cicloId, int impacto, int probabilidad) {
		return """
				{"descripcion":"Riesgo de un ciclo","cicloId":%s,"impacto":%d,"probabilidad":%d}"""
				.formatted(cicloId, impacto, probabilidad);
	}

	private Long crearCiclo(Escenario e, String nombre) throws Exception {
		String cuerpo = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/ciclos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"" + nombre + "\"}"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
	}

	@Test
	void elRiesgoSeCuelgaDeUnCicloDelProyectoYDevuelveSuNombre() throws Exception {
		Escenario e = armarEscenario();
		Long cicloId = crearCiclo(e, "Ventas y cobranzas");

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(riesgoDeCicloJson(cicloId, 4, 3)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.cicloId").value(cicloId))
				.andExpect(jsonPath("$.cicloNombre").value("Ventas y cobranzas"));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/riesgos").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$[0].cicloNombre").value("Ventas y cobranzas"));
	}

	// Sin esto, con adivinar un id se leería el nombre de un ciclo de otro proyecto en la respuesta.
	@Test
	void unCicloDeOtroProyectoDevuelve400() throws Exception {
		Escenario e = armarEscenario();
		Long cicloAjeno = crearCiclo(armarEscenario(), "Compras");

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(riesgoDeCicloJson(cicloAjeno, 4, 3)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.startsWith("cicloId")));
	}

	@Test
	void elMapaDeCalorSePuedePedirPorCiclo() throws Exception {
		Escenario e = armarEscenario();
		Long ventas = crearCiclo(e, "Ventas");
		Long compras = crearCiclo(e, "Compras");
		for (String cuerpo : List.of(
				riesgoDeCicloJson(ventas, 3, 3), riesgoDeCicloJson(ventas, 3, 3), riesgoDeCicloJson(compras, 3, 3),
				riesgoDeCicloJson(null, 5, 5))) {
			mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
							.header("Authorization", "Bearer " + e.token())
							.contentType(MediaType.APPLICATION_JSON)
							.content(cuerpo))
					.andExpect(status().isCreated());
		}

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/riesgos/mapa-calor?cicloId=" + ventas)
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.length()").value(25))
				.andExpect(jsonPath("$[?(@.impacto==3 && @.probabilidad==3)].cantidadRiesgos").value(2))
				.andExpect(jsonPath("$[?(@.impacto==5 && @.probabilidad==5)].cantidadRiesgos").value(0));
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/riesgos/mapa-calor")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$[?(@.impacto==3 && @.probabilidad==3)].cantidadRiesgos").value(3))
				.andExpect(jsonPath("$[?(@.impacto==5 && @.probabilidad==5)].cantidadRiesgos").value(1));
	}

	// Con la fase 4.3 ya APROBADO, crear un riesgo nuevo queda bloqueado — 409, igual que el resto del contenido.
	@Test
	void postYPutSobreFaseAprobadaDevuelve409() throws Exception {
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
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/revisar").header("Authorization", "Bearer " + tokenRevisor))
				.andExpect(status().isOk());
		// V37: revisada ya no se edita, para que el socio apruebe lo mismo que el revisor revisó.
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(1, 1)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.detail").value("No se puede editar contenido de una fase en estado REVISADO"));
		Usuario socio = crearUsuario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/miembros")
				.header("Authorization", "Bearer " + tokenRevisor)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"usuarioId\":%d,\"rol\":\"SOCIO\"}".formatted(socio.getId())));
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/aprobar").header("Authorization", "Bearer " + token(socio.getEmail())))
				.andExpect(status().isOk());

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(1, 1)))
				.andExpect(status().isConflict());
	}

	// Un usuario ajeno al proyecto no puede listar riesgos ni editar uno puntual — 403 en ambas rutas
	// (/fases/{id}/riesgos y /riesgos/{id}, cada una con su propio guard de seguridad).
	@Test
	void noMiembroRecibe403() throws Exception {
		Escenario e = armarEscenario();
		Usuario ajeno = crearUsuario();
		String tokenAjeno = token(ajeno.getEmail());
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/riesgos").header("Authorization", "Bearer " + tokenAjeno))
				.andExpect(status().isForbidden());

		String response = mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(2, 2)))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long riesgoId = ((Number) JsonPath.read(response, "$.id")).longValue();

		mockMvc.perform(put("/api/v1/riesgos/" + riesgoId)
						.header("Authorization", "Bearer " + tokenAjeno)
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(2, 2)))
				.andExpect(status().isForbidden());
	}

	// @Version sobre actualizado_en detecta ediciones concurrentes de un riesgo, igual que en materialidad.
	@Test
	void bloqueoOptimistaRechazaLaSegundaEscrituraConcurrente() throws Exception {
		Escenario e = armarEscenario();
		String response = mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(1, 1)))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long riesgoId = ((Number) JsonPath.read(response, "$.id")).longValue();

		Riesgo copiaA = riesgoRepository.findById(riesgoId).orElseThrow();
		Riesgo copiaB = riesgoRepository.findById(riesgoId).orElseThrow();

		copiaA.setComentarios("Editado por A");
		riesgoRepository.save(copiaA);

		copiaB.setComentarios("Editado por B (stale)");
		assertThrows(OptimisticLockingFailureException.class, () -> riesgoRepository.save(copiaB));
	}

	// esMiembroDeRiesgo resuelve riesgo->fase->proyecto antes de autorizar: si el riesgo no existe, el chequeo
	// de seguridad ya da 403 antes de llegar al service (nunca se ve el 404 de RiesgoNoEncontradoException).
	@Test
	void riesgoInexistenteRecibe403() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(put("/api/v1/riesgos/999999")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearRiesgoJson(1, 1)))
				.andExpect(status().isForbidden());
	}

	// V43 (2026-10-01, Dr. Mendoza): por qué ese impacto y esa probabilidad. Se guarda, se edita y tiene tope.
	@Test
	void laJustificacionDelNivelSeGuardaSeEditaYTieneTope() throws Exception {
		Escenario e = armarEscenario();
		String creado = mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"descripcion":"Ventas sin respaldo","impacto":4,"probabilidad":3,\
								"justificacionNivel":"Las ventas son la cuenta mas grande"}"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.justificacionNivel").value("Las ventas son la cuenta mas grande"))
				.andReturn().getResponse().getContentAsString();
		Long riesgoId = ((Number) JsonPath.read(creado, "$.id")).longValue();

		mockMvc.perform(put("/api/v1/riesgos/" + riesgoId)
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"descripcion":"Ventas sin respaldo","impacto":2,"probabilidad":3,\
								"justificacionNivel":"Se bajo el impacto: la cuenta se concilia cada mes"}"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.justificacionNivel").value("Se bajo el impacto: la cuenta se concilia cada mes"));

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/riesgos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"descripcion\":\"Otro\",\"justificacionNivel\":\"%s\"}".formatted("x".repeat(5001))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("justificacionNivel")));
	}
}
