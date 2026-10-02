package bo.edu.ucb.saducb;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Casos que por el contexto no deberían ser posibles (revisión de entradas, 2026-10-01). Antes de esto, cada uno o
 * se aceptaba o reventaba con un 500; ahora responden 400 nombrando el campo.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ValidacionDeEntradasTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private FaseRepository faseRepository;

	@Value("${sad-ucb.storage.local.directorio}")
	private String directorioStorage;

	private record Escenario(Usuario usuario, String token, Long proyectoId, Map<String, Long> fases) {
	}

	private Usuario crearUsuario() {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Validación");
		usuario.setEmail("test-" + UUID.randomUUID() + "@ucb.edu.bo");
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(RolSistema.USUARIO);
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

	private String proyectoJson(String extra) {
		return """
				{"nombre":"Validación %s","razonSocial":"Empresa","fechaInicio":"2026-01-01","fechaFin":"2026-06-30",\
				"moneda":"BOB","periodo":"2026-1","rolCreador":"SOCIO"%s}""".formatted(UUID.randomUUID(), extra);
	}

	private Escenario escenario() throws Exception {
		Usuario usuario = crearUsuario();
		String token = token(usuario);
		String creado = mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(proyectoJson(",\"miembros\":[]")))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		Long proyectoId = ((Number) JsonPath.read(creado, "$.id")).longValue();
		Map<String, Long> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId).stream()
				.collect(Collectors.toMap(Fase::getCodigo, Fase::getId));
		return new Escenario(usuario, token, proyectoId, fases);
	}

	private org.springframework.test.web.servlet.ResultActions enviar(
			String token, org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder peticion, String json)
			throws Exception {
		return mockMvc.perform(peticion
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json));
	}

	// --- Archivos ------------------------------------------------------------------------------------------------

	/** Un nombre armado a mano con ../ sacaba el archivo de su carpeta (path traversal). */
	@Test
	void unNombreDeArchivoConBarrasSeGuardaSoloConSuUltimoSegmento() throws Exception {
		Escenario e = escenario();
		String marca = "afuera-" + UUID.randomUUID() + ".pdf";
		MockMultipartFile archivo = new MockMultipartFile(
				"archivo", "../../../../../../" + marca, "application/pdf", "%PDF-1.4 hola".getBytes(StandardCharsets.UTF_8));

		mockMvc.perform(multipart("/api/v1/evidencias")
						.file(archivo)
						.param("faseId", e.fases().get("1.1").toString())
						.param("contexto", "OTRO")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.nombreArchivo").value(marca));

		// Se busca desde la carpeta de más arriba que se pueda: con seis ../ el archivo antes salía del almacenamiento.
		Path base = Path.of(directorioStorage).toAbsolutePath().normalize();
		Path raiz = base.getParent().getParent();
		try (var archivos = Files.walk(raiz)) {
			assertThat(archivos.filter(p -> p.getFileName().toString().endsWith(marca)))
					.singleElement()
					.satisfies(p -> assertThat(base.relativize(p).toString().replace('\\', '/'))
							.startsWith("proyecto/" + e.proyectoId() + "/fase/1.1/"));
		}
	}

	/** Un nombre de 400 caracteres no entraba en la columna (VARCHAR 255): 500. */
	@Test
	void unNombreDeArchivoMuyLargoSeRecortaConservandoLaExtension() throws Exception {
		Escenario e = escenario();
		MockMultipartFile archivo = new MockMultipartFile(
				"archivo", "x".repeat(400) + ".pdf", "application/pdf", "%PDF-1.4 hola".getBytes(StandardCharsets.UTF_8));

		String r = mockMvc.perform(multipart("/api/v1/evidencias")
						.file(archivo)
						.param("faseId", e.fases().get("1.1").toString())
						.param("contexto", "OTRO")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		String nombre = JsonPath.read(r, "$.nombreArchivo");
		assertThat(nombre).hasSize(200).endsWith(".pdf");
	}

	/** La población del muestreo y el MPA tienen su propio flujo: por la subida genérica se colaban en cualquier fase. */
	@Test
	void laSubidaGenericaNoCreaUnMpaFinalNiUnaPoblacion() throws Exception {
		Escenario e = escenario();
		for (String contexto : new String[] {"MPA_FINAL", "MPA_BORRADOR", "POBLACION_MUESTREO"}) {
			MockMultipartFile archivo = new MockMultipartFile(
					"archivo", "a.pdf", "application/pdf", "%PDF-1.4 hola".getBytes(StandardCharsets.UTF_8));
			mockMvc.perform(multipart("/api/v1/evidencias")
							.file(archivo)
							.param("faseId", e.fases().get("1.1").toString())
							.param("contexto", contexto)
							.header("Authorization", "Bearer " + e.token()))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.detail").value(containsString("contexto")));
		}
	}

	// --- Montos y largos con el tope de su columna -----------------------------------------------------------------

	@Test
	void horasPresupuestadasDeUnMillonDan400() throws Exception {
		Usuario u = crearUsuario();
		enviar(token(u), post("/api/v1/proyectos"), proyectoJson(",\"horasPresupuestadas\":1000000,\"miembros\":[]"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("horasPresupuestadas")));
	}

	@Test
	void presupuestoNegativoOFueraDeLaColumnaDa400() throws Exception {
		Escenario e = escenario();
		String ruta = "/api/v1/fases/" + e.fases().get("2.2") + "/tiempo-recurso";
		for (String monto : new String[] {"-100", "10000000000"}) {
			enviar(e.token(), put(ruta), "{\"presupuesto\":%s,\"sucursales\":[],\"entregables\":[]}".formatted(monto))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.detail").value(containsString("presupuesto")));
		}
	}

	@Test
	void saldoDeMaterialidadEspecificaFueraDeLaColumnaDa400() throws Exception {
		Escenario e = escenario();
		enviar(e.token(), put("/api/v1/fases/" + e.fases().get("4.1") + "/materialidad"), """
				{"empresaPie":true,"baseMaterialidadEspecifica":1000,\
				"materialidadesEspecificas":[{"cuenta":"Caja","saldo":1000000000000000,"orden":1}]}""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("saldo")));
	}

	@Test
	void unCicloDeMasDe150CaracteresDa400() throws Exception {
		Escenario e = escenario();
		enviar(e.token(), post("/api/v1/proyectos/" + e.proyectoId() + "/ciclos"), "{\"nombre\":\"%s\"}".formatted("x".repeat(151)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("nombre")));
	}

	// --- Cada cosa en su lugar -----------------------------------------------------------------------------------

	@Test
	void elMismoMiembroDosVecesEnElAltaDa400() throws Exception {
		Usuario u = crearUsuario();
		Usuario otro = crearUsuario();
		String miembros = ",\"miembros\":[{\"usuarioId\":%d,\"rol\":\"JUNIOR\"},{\"usuarioId\":%d,\"rol\":\"SENIOR\"}]"
				.formatted(otro.getId(), otro.getId());
		enviar(token(u), post("/api/v1/proyectos"), proyectoJson(miembros))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("dos veces")));
	}

	@Test
	void unMuestreoSoloSeCreaEnLa42() throws Exception {
		Escenario e = escenario();
		enviar(e.token(), post("/api/v1/fases/" + e.fases().get("1.1") + "/muestreos"), "{\"nombre\":\"Fuera de lugar\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("4.2")));
	}

	@Test
	void unRiesgoSoloSeCreaEnLa43() throws Exception {
		Escenario e = escenario();
		enviar(e.token(), post("/api/v1/fases/" + e.fases().get("1.1") + "/riesgos"), """
				{"descripcion":"Riesgo","manejoRiesgo":"MITIGAR","impacto":3,"probabilidad":3}""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("4.3")));
	}

	@Test
	void laFilaDeCabeceraCeroDa400() throws Exception {
		Escenario e = escenario();
		String creado = enviar(e.token(), post("/api/v1/fases/" + e.fases().get("4.2") + "/muestreos"), "{\"nombre\":\"M\"}")
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		Number id = JsonPath.read(creado, "$.id");
		MockMultipartFile csv = new MockMultipartFile(
				"archivo", "p.csv", "text/csv", "Código;Saldo\nC1;10\n".getBytes(StandardCharsets.UTF_8));
		mockMvc.perform(multipart("/api/v1/muestreos/" + id + "/poblacion")
						.file(csv)
						.param("filaHeader", "0")
						.param("colCodigo", "0")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("filaHeader")));
	}

	@Test
	void nadieSePoneNotaASiMismo() throws Exception {
		Escenario e = escenario();
		enviar(e.token(), post("/api/v1/proyectos/" + e.proyectoId() + "/evaluaciones"),
						"{\"usuarioId\":%d,\"nota\":100}".formatted(e.usuario().getId()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("ti mismo")));
	}

	@Test
	void soloSeEvaluaAMiembrosDelProyecto() throws Exception {
		Escenario e = escenario();
		Usuario ajeno = crearUsuario();
		enviar(e.token(), post("/api/v1/proyectos/" + e.proyectoId() + "/evaluaciones"),
						"{\"usuarioId\":%d,\"nota\":80}".formatted(ajeno.getId()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("no es miembro")));
	}

	// --- Textos libres con tope (2026-10-01) ------------------------------------------------------------------------

	@Test
	void losTextosLibresDeRiesgosHallazgosYObservacionesTienenTope() throws Exception {
		Escenario e = escenario();
		String largo = "x".repeat(5001);
		enviar(e.token(), post("/api/v1/fases/" + e.fases().get("4.3") + "/riesgos"),
						"{\"descripcion\":\"%s\",\"impacto\":3,\"probabilidad\":3}".formatted(largo))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("descripcion")));
		enviar(e.token(), post("/api/v1/proyectos/" + e.proyectoId() + "/hallazgos"), "{\"causa\":\"%s\"}".formatted(largo))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("causa")));
		enviar(e.token(), post("/api/v1/fases/" + e.fases().get("1.1") + "/observar"), "{\"comentario\":\"%s\"}".formatted(largo))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("comentario")));
		// Justo en el tope, entra.
		enviar(e.token(), post("/api/v1/proyectos/" + e.proyectoId() + "/hallazgos"),
						"{\"causa\":\"%s\"}".formatted("x".repeat(5000)))
				.andExpect(status().isCreated());
	}

	// --- Fechas razonables (2026-10-01) -----------------------------------------------------------------------------

	private String proyectoConFechas(String inicio, String fin) {
		return """
				{"nombre":"Fechas %s","razonSocial":"Empresa","fechaInicio":"%s","fechaFin":"%s",				"moneda":"BOB","periodo":"2026-1","rolCreador":"SOCIO","miembros":[]}""".formatted(UUID.randomUUID(), inicio, fin);
	}

	@Test
	void unProyectoNoEmpiezaAntesDel2000() throws Exception {
		enviar(token(crearUsuario()), post("/api/v1/proyectos"), proyectoConFechas("0001-01-01", "2026-06-30"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("01/01/2000")));
	}

	@Test
	void unProyectoNoTerminaMasDeDiezAniosAdelante() throws Exception {
		String lejos = java.time.LocalDate.now().plusYears(11).toString();
		String inicio = java.time.LocalDate.now().plusYears(8).toString();
		enviar(token(crearUsuario()), post("/api/v1/proyectos"), proyectoConFechas(inicio, lejos))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("posterior")));
	}

	@Test
	void unEncargoNoDuraMasDeCincoAnios() throws Exception {
		enviar(token(crearUsuario()), post("/api/v1/proyectos"), proyectoConFechas("2026-01-01", "2031-01-02"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("5 años")));
		// Cinco años justos, sí.
		enviar(token(crearUsuario()), post("/api/v1/proyectos"), proyectoConFechas("2026-01-01", "2031-01-01"))
				.andExpect(status().isCreated());
	}

	@Test
	void elTrabajoDeCampoTambienTieneTopeEn22() throws Exception {
		Escenario e = escenario();
		enviar(e.token(), put("/api/v1/fases/" + e.fases().get("2.2") + "/tiempo-recurso"), """
				{"fechaTrabajoCampoInicio":"2026-01-01","fechaTrabajoCampoFin":"2032-01-01","sucursales":[],"entregables":[]}""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("trabajo de campo")));
		enviar(e.token(), put("/api/v1/fases/" + e.fases().get("2.2") + "/tiempo-recurso"), """
				{"fechaReunionCierreGerencia":"1990-05-05","sucursales":[],"entregables":[]}""")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("reunión de cierre")));
	}

	// --- Ciclos: mismo nombre sin importar mayúsculas, tildes ni espacios (2026-10-01) ------------------------------

	@Test
	void unCicloQueSoloDifiereEnMayusculasTildesOEspaciosEsElMismo() throws Exception {
		Escenario e = escenario();
		String ruta = "/api/v1/proyectos/" + e.proyectoId() + "/ciclos";
		String creado = enviar(e.token(), post(ruta), "{\"nombre\":\"  Compras   y pagos \"}")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.nombre").value("Compras y pagos"))
				.andReturn().getResponse().getContentAsString();
		for (String variante : new String[] {"compras y pagos", "CÓMPRAS Y PAGOS", "Compras  y  págos"}) {
			enviar(e.token(), post(ruta), "{\"nombre\":\"%s\"}".formatted(variante))
					.andExpect(status().isConflict())
					.andExpect(jsonPath("$.detail").value(containsString("Compras y pagos")));
		}
		// Renombrarse a una variante de sí mismo está permitido.
		Number id = JsonPath.read(creado, "$.id");
		enviar(e.token(), put("/api/v1/ciclos/" + id), "{\"nombre\":\"COMPRAS Y PAGOS\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nombre").value("COMPRAS Y PAGOS"));
		// Y renombrar otro ciclo a ese nombre, no.
		String otro = enviar(e.token(), post(ruta), "{\"nombre\":\"Ventas\"}")
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		Number otroId = JsonPath.read(otro, "$.id");
		enviar(e.token(), put("/api/v1/ciclos/" + otroId), "{\"nombre\":\"compras y pagos\"}")
				.andExpect(status().isConflict());
	}
}
