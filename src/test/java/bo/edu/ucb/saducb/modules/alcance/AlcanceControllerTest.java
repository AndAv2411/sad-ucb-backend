package bo.edu.ucb.saducb.modules.alcance;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.hamcrest.Matchers.containsString;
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
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class AlcanceControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private FaseRepository faseRepository;

	private Usuario crearUsuario() {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Alcance");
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

	private record Escenario(String token, Long faseId, Long faseTiempoRecursoId) {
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
		Long faseAlcanceObjetivo = fases.stream().filter(f -> f.getCodigo().equals("2.1")).findFirst().orElseThrow().getId();
		Long faseTiempoRecurso = fases.stream().filter(f -> f.getCodigo().equals("2.2")).findFirst().orElseThrow().getId();
		return new Escenario(token, faseAlcanceObjetivo, faseTiempoRecurso);
	}

	// El PUT de alcance-objetivo reemplaza la lista completa del equipo del encargo (mismo patrón que competidores en Sprint 4).
	@Test
	void alcanceObjetivoGuardaYReemplazaEquipo() throws Exception {
		Escenario e = armarEscenario();
		String body1 = """
				{"objetivoPrincipal":"Emitir opinion sobre EEFF","objetivosEspecificos":"Verificar saldos",\
				"alcanceTrabajo":"Auditoria integral","equipo":[{"nombre":"Ana Perez","cargo":"Gerente","responsabilidad":"Supervision","orden":1}]}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/alcance-objetivo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body1))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.equipo.length()").value(1));

		String body2 = """
				{"objetivoPrincipal":"Emitir opinion sobre EEFF","objetivosEspecificos":"Verificar saldos",\
				"alcanceTrabajo":"Auditoria integral","equipo":[]}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/alcance-objetivo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body2))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.equipo.length()").value(0));
	}

	// tiempo_recurso_entregable tiene UNIQUE(tiempo_recurso_id, tipo_entregable) — mandar el mismo tipo dos veces
	// en el mismo request se valida en el service y rechaza con 400, en vez de dejar que el UNIQUE de Postgres tire un error crudo.
	@Test
	void tiempoRecursoConEntregableDuplicadoDevuelve400() throws Exception {
		Escenario e = armarEscenario();
		Long faseTiempoRecurso = e.faseTiempoRecursoId();
		String body = """
				{"presupuesto":1000,"moneda":"BOB","fechaInicio":"2026-01-01","fechaFin":"2026-06-30",\
				"fechaTrabajoCampoInicio":"2026-02-01","fechaTrabajoCampoFin":"2026-03-01",\
				"fechaReunionCierreGerencia":"2026-06-15","sucursales":[{"nombreSucursal":"La Paz","orden":1}],\
				"entregables":["DICTAMEN","DICTAMEN"]}""";
		mockMvc.perform(put("/api/v1/fases/" + faseTiempoRecurso + "/tiempo-recurso")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isBadRequest());
	}

	// Guardar tiempo-recurso con sucursales y entregables (tipos distintos, sin duplicados) funciona y persiste ambas listas hijas.
	@Test
	void tiempoRecursoGuardaSucursalesYEntregables() throws Exception {
		Escenario e = armarEscenario();
		Long faseTiempoRecurso = e.faseTiempoRecursoId();
		String body = """
				{"presupuesto":1500.50,"moneda":"USD","fechaInicio":"2026-01-01","fechaFin":"2026-06-30",\
				"fechaTrabajoCampoInicio":"2026-02-01","fechaTrabajoCampoFin":"2026-03-01",\
				"fechaReunionCierreGerencia":"2026-06-15",\
				"sucursales":[{"nombreSucursal":"La Paz","orden":1},{"nombreSucursal":"Santa Cruz","orden":2}],\
				"entregables":["DICTAMEN","CARTA_CONTROL_INTERNO"]}""";
		mockMvc.perform(put("/api/v1/fases/" + faseTiempoRecurso + "/tiempo-recurso")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.sucursales.length()").value(2))
				.andExpect(jsonPath("$.entregables.length()").value(2));
	}

	/**
	 * REGRESIÓN (2026-10-04): volver a guardar la 2.2 con los mismos entregables daba 500. El reemplazo borraba y
	 * volvía a insertar, pero Hibernate ejecuta las inserciones antes que los borrados al hacer flush, y
	 * {@code tiempo_recurso_entregable} tiene UNIQUE(tiempo_recurso_id, tipo_entregable): la fila nueva chocaba con la
	 * vieja, que todavía estaba. Las sucursales no fallaban solo porque no tienen restricción única. Salió al cargar
	 * dos veces el proyecto de prueba de las auditorías; ningún test guardaba dos veces con entregables.
	 */
	@Test
	void tiempoRecursoSeVuelveAGuardarConLosMismosEntregables() throws Exception {
		Escenario e = armarEscenario();
		String body = """
				{"sucursales":[{"nombreSucursal":"La Paz","orden":1}],"entregables":["DICTAMEN","INFORME_FISCAL"]}""";
		for (int vez = 0; vez < 2; vez++) {
			mockMvc.perform(put("/api/v1/fases/" + e.faseTiempoRecursoId() + "/tiempo-recurso")
							.header("Authorization", "Bearer " + e.token())
							.contentType(MediaType.APPLICATION_JSON)
							.content(body))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.entregables.length()").value(2));
		}
		mockMvc.perform(get("/api/v1/fases/" + e.faseTiempoRecursoId() + "/tiempo-recurso")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.entregables.length()").value(2))
				.andExpect(jsonPath("$.sucursales.length()").value(1));
	}

	// Mismo mecanismo de bloqueo optimista que en Conocimiento (ver ConocimientoControllerTest): version
	// correcta funciona y sube, version vieja reusada da 409 sin alterar los datos ni la lista hija.
	@Test
	void versionDesactualizadaDaConflictoYNoAlteraLosDatosNiLaListaHija() throws Exception {
		Escenario e = armarEscenario();
		String primerBody = """
				{"objetivoPrincipal":"Emitir opinion sobre EEFF","objetivosEspecificos":"Verificar saldos",\
				"alcanceTrabajo":"Auditoria integral",\
				"equipo":[{"nombre":"Ana Perez","cargo":"Gerente","responsabilidad":"Supervision","orden":1}],\
				"version":null}""";
		String primeraRespuesta = mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/alcance-objetivo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(primerBody))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		String versionVieja = JsonPath.read(primeraRespuesta, "$.version");

		String segundoBody = """
				{"objetivoPrincipal":"Objetivo actualizado","objetivosEspecificos":"Verificar saldos",\
				"alcanceTrabajo":"Auditoria integral","equipo":[],"version":"%s"}""".formatted(versionVieja);
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/alcance-objetivo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(segundoBody))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.objetivoPrincipal").value("Objetivo actualizado"))
				.andExpect(jsonPath("$.version").value(org.hamcrest.Matchers.not(versionVieja)));

		String tercerBody = """
				{"objetivoPrincipal":"Deberia ser rechazado","objetivosEspecificos":null,"alcanceTrabajo":null,\
				"equipo":[{"nombre":"Intruso","cargo":"x","responsabilidad":"y","orden":1}],"version":"%s"}"""
				.formatted(versionVieja);
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/alcance-objetivo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(tercerBody))
				.andExpect(status().isConflict());

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/alcance-objetivo").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.objetivoPrincipal").value("Objetivo actualizado"))
				.andExpect(jsonPath("$.equipo.length()").value(0));
	}

	// Un usuario ajeno al proyecto no puede ver alcance-objetivo — 403.
	@Test
	void noMiembroRecibe403() throws Exception {
		Escenario e = armarEscenario();
		Usuario ajeno = crearUsuario();
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/alcance-objetivo").header("Authorization", "Bearer " + token(ajeno.getEmail())))
				.andExpect(status().isForbidden());
	}

	// --- Validación de las listas anidadas (equipo y sucursales) --------------------------------

	/**
	 * Las dos listas de este módulo tenían el mismo defecto que los competidores de la fase 1: se
	 * declaraban sin {@code @Valid}, así que el {@code @NotBlank} de sus records <b>no se
	 * evaluaba</b>. Corregido el 2026-09-21; estos dos tests son lo que evita que vuelva.
	 */
	@Test
	void miembroDelEquipoSinNombreDevuelve400() throws Exception {
		Escenario e = armarEscenario();

		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/alcance-objetivo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"objetivoPrincipal":"Auditar","equipo":[{"nombre":"","cargo":"Senior","orden":1}]}"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Error de validación"));
	}

	@Test
	void sucursalSinNombreDevuelve400() throws Exception {
		Escenario e = armarEscenario();

		mockMvc.perform(put("/api/v1/fases/" + e.faseTiempoRecursoId() + "/tiempo-recurso")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"presupuesto":1000.00,"moneda":"BOB","sucursales":[{"nombreSucursal":" ","orden":1}]}"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Error de validación"));
	}

	/**
	 * {@code equipo_encargo.cargo} es {@code VARCHAR(100)}. Sin {@code @Size} esto era un 500 crudo
	 * de Postgres; ahora nombra el campo. Se prueban los dos bordes: 100 justos pasan, 101 no.
	 */
	@Test
	void cargoDelEquipoDemasiadoLargoDevuelve400() throws Exception {
		Escenario e = armarEscenario();
		String json = """
				{"objetivoPrincipal":"Auditar","equipo":[{"nombre":"Ana","cargo":"%s","orden":1}]}""";

		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/alcance-objetivo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(json.formatted("a".repeat(100))))
				.andExpect(status().isOk());

		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/alcance-objetivo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(json.formatted("a".repeat(101))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Error de validación"))
				.andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("cargo")));
	}

	/**
	 * Un rango que termina antes de empezar se rechaza con 400 (2026-09-22). Hasta esta fecha entraba y quedaba
	 * guardado: la sub-fase 2.2 no validaba ninguna de sus cinco fechas, y el borrador del MPA lo imprimía tal cual.
	 * La pantalla ahora tampoco deja elegirlo, pero la regla tiene que vivir también acá: lo que solo valida el
	 * cliente, no está validado.
	 */
	@Test
	void tiempoRecursoConFinAnteriorAlInicioDevuelve400() throws Exception {
		Escenario e = armarEscenario();
		String body = """
				{"presupuesto":1000,"moneda":"BOB","fechaInicio":"2026-06-30","fechaFin":"2026-01-01"}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseTiempoRecursoId() + "/tiempo-recurso")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Fechas inválidas"));
	}

	/** El trabajo de campo es el otro par, y se valida igual que el del encargo. */
	@Test
	void tiempoRecursoConTrabajoDeCampoInvertidoDevuelve400() throws Exception {
		Escenario e = armarEscenario();
		String body = """
				{"presupuesto":1000,"moneda":"BOB","fechaInicio":"2026-01-01","fechaFin":"2026-06-30",\
				"fechaTrabajoCampoInicio":"2026-03-01","fechaTrabajoCampoFin":"2026-02-01"}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseTiempoRecursoId() + "/tiempo-recurso")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("trabajo de campo")));
	}

	/**
	 * Media fecha no es un rango inválido: la pantalla se llena de a poco y guardar solo el inicio, o solo el fin,
	 * es normal. Solo se compara cuando están las dos. Tampoco se encadena nada más: que el trabajo de campo caiga
	 * fuera del período del encargo, o que la reunión de cierre sea antes, se guarda sin chistar — es criterio del
	 * equipo, no una regla del sistema (decisión del usuario, 2026-09-22).
	 */
	@Test
	void tiempoRecursoAceptaFechasSueltasYOrdenesPocoHabituales() throws Exception {
		Escenario e = armarEscenario();
		String body = """
				{"presupuesto":1000,"moneda":"BOB","fechaInicio":"2026-03-01",\
				"fechaTrabajoCampoInicio":"2026-01-05","fechaTrabajoCampoFin":"2026-01-20",\
				"fechaReunionCierreGerencia":"2026-01-02"}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseTiempoRecursoId() + "/tiempo-recurso")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.fechaFin").doesNotExist())
				.andExpect(jsonPath("$.fechaReunionCierreGerencia").value("2026-01-02"));
	}

	// V43 (2026-10-01, Dr. Mendoza): «Enfoque de la auditoría» en 2.1, texto libre con el tope de los demás.
	@Test
	void elEnfoqueDeLaAuditoriaSeGuardaConElAlcanceYTieneTope() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/alcance-objetivo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"objetivoPrincipal":"Emitir opinion","enfoqueAuditoria":"Basado en riesgos","equipo":[]}"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.enfoqueAuditoria").value("Basado en riesgos"));

		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/alcance-objetivo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"enfoqueAuditoria\":\"%s\",\"equipo\":[]}".formatted("x".repeat(5001))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("enfoqueAuditoria")));
	}
}
