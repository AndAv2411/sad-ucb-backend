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
				{"sectorEconomico":"Retail","marcoRegulatorio":"Ley de comercio","marcoNormativo":null,\
				"factoresEconomicosActuales":"Inflacion moderada","objetivosEstrategias":null,\
				"competidores":[{"razonSocial":"Competidor A","orden":1},{"razonSocial":"Competidor B","orden":2}]}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/entorno-externo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body1))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.competidores.length()").value(2));

		String body2 = """
				{"sectorEconomico":"Retail","marcoRegulatorio":"Ley de comercio","marcoNormativo":null,\
				"factoresEconomicosActuales":"Inflacion moderada","objetivosEstrategias":null,\
				"competidores":[{"razonSocial":"Competidor C","orden":1}]}""";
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

	// Pedido de la cátedra (2026-09-19): el marco regulatorio (leyes y entes que rigen a la entidad) y el
	// marco normativo (normas contables y de auditoría del encargo) son campos distintos y cada uno viaja
	// en su propia clave. EntornoExternoResponse es un record posicional con los dos String contiguos:
	// invertirlos compila sin ninguna advertencia, así que los valores son distintos y reconocibles a
	// propósito. Se comprueba sobre el PUT y sobre un GET posterior porque son dos mapeos distintos: el
	// PUT devuelve la entidad en memoria y el GET la relee de la base.
	@Test
	void guardaLosDosMarcosYLosObjetivosPorSeparado() throws Exception {
		Escenario e = armarEscenario();
		String body = """
				{"sectorEconomico":"Servicios financieros","marcoRegulatorio":"Ley 393 y circulares de ASFI",\
				"marcoNormativo":"NIIF para las PYMES; auditoria bajo NIA",\
				"factoresEconomicosActuales":"Tipo de cambio fijo","objetivosEstrategias":"Crecer en cartera PYME",\
				"cumplimientoLeyes":"Sin sanciones de ASFI en la gestion","competidores":[]}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/entorno-externo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.marcoRegulatorio").value("Ley 393 y circulares de ASFI"))
				.andExpect(jsonPath("$.marcoNormativo").value("NIIF para las PYMES; auditoria bajo NIA"))
				.andExpect(jsonPath("$.objetivosEstrategias").value("Crecer en cartera PYME"))
				.andExpect(jsonPath("$.cumplimientoLeyes").value("Sin sanciones de ASFI en la gestion"));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/entorno-externo").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.marcoRegulatorio").value("Ley 393 y circulares de ASFI"))
				.andExpect(jsonPath("$.marcoNormativo").value("NIIF para las PYMES; auditoria bajo NIA"))
				.andExpect(jsonPath("$.objetivosEstrategias").value("Crecer en cartera PYME"))
				.andExpect(jsonPath("$.cumplimientoLeyes").value("Sin sanciones de ASFI en la gestion"));
	}

	// Caso simple sin lista hija: guardar naturaleza de la entidad y releerla devuelve los mismos datos.
	@Test
	void naturalezaEntidadGuardaYLee() throws Exception {
		Escenario e = armarEscenario();
		String body = """
				{"actividadPrincipal":"Venta al por menor","estructuraPropiedad":"Sociedad Anonima",\
				"principalesClientes":"Consumidor final","entornoTi":"Sistema contable en la nube",\
				"partesRelacionadas":"Alquila su local al gerente general"}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/naturaleza-entidad")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.actividadPrincipal").value("Venta al por menor"))
				.andExpect(jsonPath("$.entornoTi").value("Sistema contable en la nube"));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/naturaleza-entidad").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.estructuraPropiedad").value("Sociedad Anonima"))
				.andExpect(jsonPath("$.entornoTi").value("Sistema contable en la nube"))
				.andExpect(jsonPath("$.partesRelacionadas").value("Alquila su local al gerente general"));
	}

	// Bug reportado desde el frontend (2026-09-09): estructuraPropiedad era VARCHAR(60), mientras sus
	// hermanas de la misma tabla (actividadPrincipal, principalesClientes) ya eran TEXT — 60 caracteres
	// no alcanzan para describir la estructura de propiedad de una sociedad.
	@Test
	void estructuraPropiedadAceptaMasDe60Caracteres() throws Exception {
		Escenario e = armarEscenario();
		String descripcionLarga =
				"Sociedad anonima con capital dividido en acciones ordinarias y preferentes, "
						+ "sujeta a las disposiciones del Codigo de Comercio boliviano.";
		String body =
				"""
				{"actividadPrincipal":"Venta al por menor","estructuraPropiedad":"%s",\
				"principalesClientes":"Consumidor final"}"""
						.formatted(descripcionLarga);
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/naturaleza-entidad")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estructuraPropiedad").value(descripcionLarga));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/naturaleza-entidad").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.estructuraPropiedad").value(descripcionLarga));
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
				{"actividadPrincipal":"x","estructuraPropiedad":"y","principalesClientes":"z"}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/naturaleza-entidad")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isConflict());
	}

	// El campo "version" del Request es opcional: mandar version:null (o no mandarlo) nunca compara
	// contra la actual — asi funciona tanto el primer PUT de una fase que aun no tiene fila como
	// cualquier cliente viejo que no conoce el campo.
	@Test
	void guardarConVersionNullNuncaComparaAunqueYaExistaUnaVersionPrevia() throws Exception {
		Escenario e = armarEscenario();
		String body = """
				{"sectorEconomico":"Retail","marcoRegulatorio":null,"marcoNormativo":null,\
				"factoresEconomicosActuales":null,"objetivosEstrategias":null,"competidores":[],"version":null}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/entorno-externo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk());

		// La fila ya tiene version asignada por el guardado anterior; version:null en este segundo PUT
		// debe seguir sin comparar y no dar 409.
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/entorno-externo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk());
	}

	// Guardar con la version correcta (la que devolvio el ultimo GET/PUT) funciona y la version sube;
	// reusar esa misma version ahora vieja en un segundo guardado da 409 y no toca los datos en base —
	// ni los campos simples ni la lista hija de competidores, que es la que un guardado destructivo
	// (borra e inserta) podria arruinar si el conflicto se detectara despues de escribir.
	@Test
	void versionDesactualizadaDaConflictoYNoAlteraLosDatosNiLaListaHija() throws Exception {
		Escenario e = armarEscenario();
		String primerBody = """
				{"sectorEconomico":"Retail","marcoRegulatorio":"Ley de comercio","marcoNormativo":null,\
				"factoresEconomicosActuales":"Inflacion moderada","objetivosEstrategias":null,\
				"competidores":[{"razonSocial":"Competidor A","orden":1}],"version":null}""";
		String primeraRespuesta = mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/entorno-externo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(primerBody))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		String versionVieja = JsonPath.read(primeraRespuesta, "$.version");

		String segundoBody = """
				{"sectorEconomico":"Manufactura","marcoRegulatorio":"Ley de comercio",\
				"marcoNormativo":"NIIF para las PYMES","factoresEconomicosActuales":"Inflacion moderada",\
				"objetivosEstrategias":"Abrir dos sucursales en 2027",\
				"competidores":[{"razonSocial":"Competidor B","orden":1},{"razonSocial":"Competidor C","orden":2}],\
				"version":"%s"}""".formatted(versionVieja);
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/entorno-externo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(segundoBody))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.sectorEconomico").value("Manufactura"))
				.andExpect(jsonPath("$.version").value(org.hamcrest.Matchers.not(versionVieja)));

		// Reusar versionVieja (ya obsoleta desde el segundo guardado) da 409 y no debe alterar nada.
		String tercerBody = """
				{"sectorEconomico":"Deberia ser rechazado","marcoRegulatorio":null,"marcoNormativo":null,\
				"factoresEconomicosActuales":null,"objetivosEstrategias":null,"competidores":[],\
				"version":"%s"}""".formatted(versionVieja);
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/entorno-externo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(tercerBody))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Conflicto de edición"));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/entorno-externo").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.sectorEconomico").value("Manufactura"))
				.andExpect(jsonPath("$.marcoNormativo").value("NIIF para las PYMES"))
				.andExpect(jsonPath("$.competidores.length()").value(2));
	}

	// @Version sobre actualizado_en detecta ediciones concurrentes: si dos copias cargadas antes de guardar
	// se guardan una tras otra, la segunda (con datos ya obsoletos) explota con OptimisticLockingFailureException.
	@Test
	void bloqueoOptimistaRechazaLaSegundaEscrituraConcurrente() throws Exception {
		Escenario e = armarEscenario();
		String body = """
				{"sectorEconomico":"Retail","marcoRegulatorio":null,"marcoNormativo":null,\
				"factoresEconomicosActuales":null,"objetivosEstrategias":null,"competidores":[]}""";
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

	// --- Validación de la lista anidada de competidores -----------------------------------------

	/**
	 * {@code CompetidorDto.razonSocial} está anotado {@code @NotBlank} desde el baseline, pero hasta
	 * el 2026-09-21 <b>esa regla no se estaba evaluando</b>: la lista se declaraba
	 * {@code List<CompetidorDto>} sin {@code @Valid}, y Bean Validation no baja a los records
	 * anidados sin esa cascada. Se podía guardar un competidor sin nombre.
	 *
	 * <p>Va antes que los tests de largo a propósito: una anotación que no corre es peor que una que
	 * falta, porque el código afirma que la regla está.
	 */
	@Test
	void competidorSinRazonSocialDevuelve400() throws Exception {
		Escenario e = armarEscenario();

		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/entorno-externo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"sectorEconomico":"Retail","competidores":[{"razonSocial":"  ","orden":1}]}"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Error de validación"));
	}

	/**
	 * El otro lado de la misma cascada: {@code entorno_externo_competidor.razon_social} es
	 * {@code VARCHAR(200)} y Postgres no recorta, rechaza. Sin {@code @Size} eso salía como un 500
	 * crudo que no le decía nada a nadie.
	 *
	 * <p>Se prueban los dos bordes, como en {@code AuthControllerTest}: 200 justos pasan, 201 no.
	 */
	@Test
	void razonSocialDeCompetidorDemasiadoLargaDevuelve400() throws Exception {
		Escenario e = armarEscenario();
		String json = """
				{"sectorEconomico":"Retail","competidores":[{"razonSocial":"%s","orden":1}]}""";

		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/entorno-externo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(json.formatted("a".repeat(200))))
				.andExpect(status().isOk());

		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/entorno-externo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(json.formatted("a".repeat(201))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Error de validación"))
				.andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("razonSocial")));
	}

	/**
	 * Los campos {@code TEXT} no producen ningún 500 —Postgres acepta lo que le manden—, así que este
	 * tope es de cordura, no de esquema: sin él, cualquiera puede mandarle megabytes de texto a la
	 * API salteándose la interfaz. El número es el mismo que el frontend ya aplica en
	 * {@code schemas/limites.ts}, para que los dos lados digan lo mismo.
	 */
	@Test
	void textoLibreDeMasDe5000CaracteresDevuelve400() throws Exception {
		Escenario e = armarEscenario();

		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/entorno-externo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"sectorEconomico":"%s"}""".formatted("a".repeat(5001))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Error de validación"))
				.andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("sectorEconomico")));
	}
}
