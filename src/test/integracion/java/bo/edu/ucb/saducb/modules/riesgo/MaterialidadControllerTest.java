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

	// Contra el caso MACOFI/SOBOCE de la cátedra: valorCalculado/materialidadCriterioMin-Max/
	// valorDesempenoCalculado se calculan en el server; valorRedondeado/valorDesempenoRedondeado son
	// entrada manual del auditor y se guardan tal cual se mandan. Acá el auditor SÍ redondea (15.000),
	// y el desempeño sale de ese redondeo: 15.000 x 75 % = 11.250. Su par es
	// elDesempenoSaleDelCalculadoCuandoNoHayRedondeo, con el caso que no redondea.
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

	/**
	 * El caso BEBA de la cátedra, que **no redondea nada** (2026-09-23).
	 *
	 * <p>Su hoja saca el desempeño del valor con todos sus decimales: ingresos 98.296.291,08 x 2 % =
	 * 1.965.925,82, y de ahí x 75 % = 1.474.444,37. Hasta hoy el desempeño salía siempre del redondeo manual, así
	 * que sin redondeo se guardaba en {@code null} y esta práctica no se podía cargar. El caso que sí redondea
	 * (arriba) tiene que seguir dando lo mismo: cuando hay redondeo, manda el redondeo.
	 */
	@Test
	void elDesempenoSaleDelCalculadoCuandoNoHayRedondeo() throws Exception {
		Escenario e = armarEscenario();
		String body = """
				{"empresaPie":false,"puntoReferencia":"Ingresos","valorBase":98296291.08,\
				"rangoPieMin":0.50,"rangoPieMax":3.00,"porcentajeSeleccionado":0.02,\
				"rangoDesempenoMin":70.00,"rangoDesempenoMax":80.00,"porcentajeDesempeno":0.75}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/materialidad")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.valorCalculado").value(1965925.82))
				.andExpect(jsonPath("$.valorRedondeado").doesNotExist())
				.andExpect(jsonPath("$.valorDesempenoCalculado").value(1474444.37));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/materialidad").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.valorDesempenoCalculado").value(1474444.37));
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
		// V37: el revisor revisa y el socio aprueba.
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/revisar").header("Authorization", "Bearer " + tokenRevisor))
				.andExpect(status().isOk());
		Usuario socio = crearUsuario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/miembros")
				.header("Authorization", "Bearer " + tokenRevisor)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"usuarioId\":%d,\"rol\":\"SOCIO\"}".formatted(socio.getId())));
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/aprobar").header("Authorization", "Bearer " + token(socio.getEmail())))
				.andExpect(status().isOk());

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

	// --- Topes de los campos numéricos (2026-09-22) -----------------------------------------------

	private void putMaterialidad(Escenario e, String body, int estadoEsperado, String detalleEmpieza) throws Exception {
		var r = mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/materialidad")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().is(estadoEsperado));
		if (detalleEmpieza != null) {
			r.andExpect(jsonPath("$.title").value("Error de validación"))
					.andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.startsWith(detalleEmpieza)));
		}
	}

	// Un negativo daba una materialidad negativa sin ningún error: el backend no validaba nada de esto y la única
	// defensa era el frontend. Cada campo responde 400 nombrando el campo.
	@Test
	void unValorNegativoDevuelve400ConElNombreDelCampo() throws Exception {
		Escenario e = armarEscenario();
		String[][] casos = {
			{"valorBase", "-1"},
			{"rangoPieMin", "-0.50"},
			{"rangoPieMax", "-2"},
			{"porcentajeSeleccionado", "-0.01"},
			{"valorRedondeado", "-490000"},
			{"porcentajeDesempeno", "-0.75"},
			{"valorDesempenoRedondeado", "-365000"},
		};
		for (String[] caso : casos) {
			putMaterialidad(e, "{\"empresaPie\":false,\"%s\":%s}".formatted(caso[0], caso[1]), 400, caso[0] + ":");
		}
	}

	// Lo que no entra en la columna era un 500 al insertar (NUMERIC(5,2) admite hasta 999,99; NUMERIC(5,4), hasta
	// 9,9999): 150 puntos de rango o un 200 % (2.0 en fracción) son datos imposibles, no un caso límite.
	@Test
	void unValorFueraDeRangoDevuelve400ConElNombreDelCampo() throws Exception {
		Escenario e = armarEscenario();
		putMaterialidad(e, "{\"empresaPie\":false,\"rangoPieMax\":150}", 400, "rangoPieMax:");
		putMaterialidad(e, "{\"empresaPie\":false,\"porcentajeSeleccionado\":2.0}", 400, "porcentajeSeleccionado:");
		putMaterialidad(e, "{\"empresaPie\":false,\"porcentajeDesempeno\":75}", 400, "porcentajeDesempeno:");
		putMaterialidad(e, "{\"empresaPie\":false,\"valorBase\":1000000000000.00}", 400, "valorBase:");
	}

	// Los bordes exactos siguen siendo válidos: 0, 100 puntos, 100 % (1.0) y el mayor monto que cabe en la columna.
	@Test
	void losBordesExactosSiSeAceptan() throws Exception {
		Escenario e = armarEscenario();
		putMaterialidad(
				e,
				"{\"empresaPie\":false,\"valorBase\":0,\"rangoPieMin\":0,\"rangoPieMax\":100,\"porcentajeSeleccionado\":1.0,"
						+ "\"valorRedondeado\":999999999999.99,\"porcentajeDesempeno\":0,\"valorDesempenoRedondeado\":0}",
				200,
				null);
	}

	// --- El % seleccionado dentro del rango PIE (2026-09-22) --------------------------------------
	// porcentajeSeleccionado va en fracción (0.05 = 5 %) y el rango en puntos porcentuales (3.00 = 3 %).

	@Test
	void unPorcentajeFueraDelRangoPieDevuelve400ConElNombreDelCampo() throws Exception {
		Escenario e = armarEscenario();
		// 5 % con un rango de 0,5 % a 2 %: el caso que se reportó.
		putMaterialidad(
				e,
				"{\"empresaPie\":false,\"rangoPieMin\":0.50,\"rangoPieMax\":2.00,\"porcentajeSeleccionado\":0.05}",
				400,
				"porcentajeSeleccionado: El % seleccionado (5 %) tiene que estar dentro del rango PIE (0,5 % – 2 %)");
		// Por debajo del mínimo también.
		putMaterialidad(
				e,
				"{\"empresaPie\":false,\"rangoPieMin\":0.50,\"rangoPieMax\":2.00,\"porcentajeSeleccionado\":0.002}",
				400,
				"porcentajeSeleccionado:");
	}

	// Los bordes cuentan como dentro: 5 % en un rango de 3 a 5 (lo que usa el ensayo) es válido.
	@Test
	void losBordesDelRangoPieSiSeAceptan() throws Exception {
		Escenario e = armarEscenario();
		putMaterialidad(e, "{\"empresaPie\":false,\"rangoPieMin\":3,\"rangoPieMax\":5,\"porcentajeSeleccionado\":0.05}", 200, null);
		putMaterialidad(e, "{\"empresaPie\":false,\"rangoPieMin\":3,\"rangoPieMax\":5,\"porcentajeSeleccionado\":0.03}", 200, null);
	}

	// Sin rango, o con el rango invertido, no hay nada que comparar: no se inventa un error que no es este.
	@Test
	void sinRangoOConRangoInvertidoNoSeCompara() throws Exception {
		Escenario e = armarEscenario();
		putMaterialidad(e, "{\"empresaPie\":false,\"porcentajeSeleccionado\":0.05}", 200, null);
		putMaterialidad(e, "{\"empresaPie\":false,\"rangoPieMin\":5,\"rangoPieMax\":3,\"porcentajeSeleccionado\":0.04}", 200, null);
	}

	// V35 (auditoría, 2026-09-30): un dato que escribe el auditor junto a cada materialidad. Puede ser una pérdida
	// (negativo) y no toca ningún cálculo: la específica sale igual con o sin él.
	@Test
	void elResultadoNormalizadoSeGuardaEnLasTresMaterialidadesYNoCambiaElCalculo() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/materialidad")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"empresaPie":false,"valorBase":296266.00,"porcentajeSeleccionado":0.05,\
								"valorRedondeado":15000.00,"porcentajeDesempeno":0.75,"valorDesempenoRedondeado":11300.00,\
								"baseMaterialidadEspecifica":2238364.00,"resultadoNormalizado":280000.50,\
								"resultadoNormalizadoDesempeno":-1200.00,"materialidadesEspecificas":[\
								{"cuenta":"Activo fijo e intangibles","saldo":1096481.00,"orden":0,"resultadoNormalizado":1000000.00}]}"""))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/materialidad").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.resultadoNormalizado").value(280000.50))
				.andExpect(jsonPath("$.resultadoNormalizadoDesempeno").value(-1200.00))
				.andExpect(jsonPath("$.materialidadesEspecificas[0].resultadoNormalizado").value(1000000.00))
				.andExpect(jsonPath("$.materialidadesEspecificas[0].materialidad").value(7908.86));
	}

	// --- El rango del % de desempeño (2026-09-23) ---------------------------------------------------
	// Como en la global: se elige un rango y el % usado tiene que caer dentro. Ejemplo de la cátedra: 70 %–80 %, 75 %.

	@Test
	void elRangoDeDesempenoSeGuardaYSeDevuelve() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/materialidad")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"empresaPie\":false,\"rangoDesempenoMin\":70.00,\"rangoDesempenoMax\":80.00,\"porcentajeDesempeno\":0.75}"))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/materialidad").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.rangoDesempenoMin").value(70.00))
				.andExpect(jsonPath("$.rangoDesempenoMax").value(80.00))
				.andExpect(jsonPath("$.porcentajeDesempeno").value(0.75));
	}

	@Test
	void unPorcentajeDeDesempenoFueraDeSuRangoDevuelve400ConElNombreDelCampo() throws Exception {
		Escenario e = armarEscenario();
		// 60 % con un rango de 70 % a 80 %.
		putMaterialidad(
				e,
				"{\"empresaPie\":false,\"rangoDesempenoMin\":70,\"rangoDesempenoMax\":80,\"porcentajeDesempeno\":0.60}",
				400,
				"porcentajeDesempeno: El % de desempeño (60 %) tiene que estar dentro del rango de desempeño (70 % – 80 %)");
		putMaterialidad(
				e,
				"{\"empresaPie\":false,\"rangoDesempenoMin\":70,\"rangoDesempenoMax\":80,\"porcentajeDesempeno\":0.85}",
				400,
				"porcentajeDesempeno:");
	}

	// Los bordes cuentan como dentro; y sin rango de desempeño el API no rechaza (hay filas guardadas así).
	@Test
	void losBordesDelRangoDeDesempenoSiSeAceptanYSinRangoNoSeCompara() throws Exception {
		Escenario e = armarEscenario();
		putMaterialidad(e, "{\"empresaPie\":false,\"rangoDesempenoMin\":70,\"rangoDesempenoMax\":80,\"porcentajeDesempeno\":0.70}", 200, null);
		putMaterialidad(e, "{\"empresaPie\":false,\"rangoDesempenoMin\":70,\"rangoDesempenoMax\":80,\"porcentajeDesempeno\":0.80}", 200, null);
		putMaterialidad(e, "{\"empresaPie\":false,\"porcentajeDesempeno\":0.75}", 200, null);
	}

	@Test
	void unRangoDeDesempenoFueraDeLimitesDevuelve400() throws Exception {
		Escenario e = armarEscenario();
		putMaterialidad(e, "{\"empresaPie\":false,\"rangoDesempenoMin\":-1}", 400, "rangoDesempenoMin:");
		putMaterialidad(e, "{\"empresaPie\":false,\"rangoDesempenoMax\":150}", 400, "rangoDesempenoMax:");
	}

	// --- Materialidad específica por cuenta (V30, 2026-09-23) ---------------------------------------
	// materialidad específica = materialidad de desempeño x raiz(saldo / base). Sale de los dos casos de la
	// cátedra, que la calculan igual con bases distintas.

	/**
	 * Las cuatro cuentas del caso BEBA, con sus montos exactos.
	 *
	 * <p>Su hoja no redondea nada: desempeño 1.474.444,37 y base los ingresos, 98.296.291,08. Si este test se
	 * cae, el número que muestra la pantalla dejó de coincidir con el papel de la cátedra.
	 */
	@Test
	void laMaterialidadEspecificaReproduceElCasoDeLaCatedra() throws Exception {
		Escenario e = armarEscenario();
		String body = """
				{"empresaPie":false,"puntoReferencia":"Ingresos","valorBase":98296291.08,				"rangoPieMin":0.50,"rangoPieMax":3.00,"porcentajeSeleccionado":0.02,				"rangoDesempenoMin":70.00,"rangoDesempenoMax":80.00,"porcentajeDesempeno":0.75,				"baseMaterialidadEspecifica":98296291.08,				"materialidadesEspecificas":[				{"cuenta":"Cuenta Corriente Banco Mercantil Santa Cruz S.A. MN","saldo":10255048.79,"orden":0},				{"cuenta":"Cuentas por cobrar comerciales","saldo":5278840.62,"orden":1},				{"cuenta":"Cuentas por cobrar comerciales","saldo":4099500.29,"orden":2},				{"cuenta":"Maquinaria","saldo":18506163.26,"orden":3}]}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/materialidad")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.valorDesempenoCalculado").value(1474444.37));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/materialidad").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.baseMaterialidadEspecifica").value(98296291.08))
				.andExpect(jsonPath("$.materialidadesEspecificas.length()").value(4))
				.andExpect(jsonPath("$.materialidadesEspecificas[0].cuenta")
						.value("Cuenta Corriente Banco Mercantil Santa Cruz S.A. MN"))
				.andExpect(jsonPath("$.materialidadesEspecificas[0].materialidad").value(476243.09))
				.andExpect(jsonPath("$.materialidadesEspecificas[1].materialidad").value(341687.51))
				.andExpect(jsonPath("$.materialidadesEspecificas[2].materialidad").value(301110.07))
				.andExpect(jsonPath("$.materialidadesEspecificas[3].materialidad").value(639761.38));
	}

	/** El otro caso, MACOFI, que sí redondea y usa el total del activo como base: 11.300 x raiz(...) = 7.908,86. */
	@Test
	void laMaterialidadEspecificaTambienReproduceElCasoQueRedondea() throws Exception {
		Escenario e = armarEscenario();
		putMaterialidad(
				e,
				"""
				{"empresaPie":false,"valorBase":296266.00,"rangoPieMin":3.00,"rangoPieMax":10.00,				"porcentajeSeleccionado":0.05,"valorRedondeado":15000.00,"porcentajeDesempeno":0.75,				"valorDesempenoRedondeado":11300.00,"baseMaterialidadEspecifica":2238364.00,				"materialidadesEspecificas":[{"cuenta":"Activo fijo e intangibles","saldo":1096481.00,"orden":0}]}""",
				200,
				null);

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/materialidad").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.materialidadesEspecificas[0].materialidad").value(7908.86));
	}

	/** Sin base no hay denominador, y el monto viene en null en vez de inventarse: el saldo igual se guarda. */
	@Test
	void sinBaseLaMaterialidadEspecificaEsNula() throws Exception {
		Escenario e = armarEscenario();
		putMaterialidad(
				e,
				"""
				{"empresaPie":false,"valorBase":296266.00,"porcentajeSeleccionado":0.05,				"valorRedondeado":15000.00,"porcentajeDesempeno":0.75,				"materialidadesEspecificas":[{"cuenta":"Activo fijo","saldo":1096481.00,"orden":0}]}""",
				200,
				null);

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/materialidad").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.materialidadesEspecificas.length()").value(1))
				.andExpect(jsonPath("$.materialidadesEspecificas[0].saldo").value(1096481.00))
				.andExpect(jsonPath("$.materialidadesEspecificas[0].materialidad").doesNotExist());
	}

	/** Mandar la lista la reemplaza entera; omitirla (null) deja lo que había, no la borra. */
	@Test
	void laListaSeReemplazaEnteraYOmitirlaNoLaBorra() throws Exception {
		Escenario e = armarEscenario();
		String conDos = """
				{"empresaPie":false,"baseMaterialidadEspecifica":1000.00,"materialidadesEspecificas":[				{"cuenta":"A","saldo":10.00,"orden":0},{"cuenta":"B","saldo":20.00,"orden":1}]}""";
		putMaterialidad(e, conDos, 200, null);
		putMaterialidad(
				e,
				"""
				{"empresaPie":false,"baseMaterialidadEspecifica":1000.00,				"materialidadesEspecificas":[{"cuenta":"C","saldo":30.00,"orden":0}]}""",
				200,
				null);
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/materialidad").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.materialidadesEspecificas.length()").value(1))
				.andExpect(jsonPath("$.materialidadesEspecificas[0].cuenta").value("C"));

		// Sin el campo: la lista queda como estaba.
		putMaterialidad(e, "{\"empresaPie\":false,\"baseMaterialidadEspecifica\":1000.00}", 200, null);
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/materialidad").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.materialidadesEspecificas.length()").value(1))
				.andExpect(jsonPath("$.materialidadesEspecificas[0].cuenta").value("C"));
	}

	/** Una cuenta sin nombre o con saldo negativo se rechaza con 400 nombrando el campo. */
	@Test
	void unaCuentaInvalidaDevuelve400() throws Exception {
		Escenario e = armarEscenario();
		putMaterialidad(
				e,
				"{\"empresaPie\":false,\"materialidadesEspecificas\":[{\"cuenta\":\"  \",\"saldo\":10.00,\"orden\":0}]}",
				400,
				"materialidadesEspecificas");
		putMaterialidad(
				e,
				"{\"empresaPie\":false,\"materialidadesEspecificas\":[{\"cuenta\":\"A\",\"saldo\":-1.00,\"orden\":0}]}",
				400,
				"materialidadesEspecificas");
	}

	/** Sin fase todavía guardada, la lista viene vacía y no en null: quien la recorra no tiene que preguntar. */
	@Test
	void laMaterialidadVaciaTraeLaListaVacia() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/materialidad").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.materialidadesEspecificas").isArray())
				.andExpect(jsonPath("$.materialidadesEspecificas.length()").value(0));
	}
}
