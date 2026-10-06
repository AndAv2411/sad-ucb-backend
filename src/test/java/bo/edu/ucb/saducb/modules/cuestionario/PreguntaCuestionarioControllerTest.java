package bo.edu.ucb.saducb.modules.cuestionario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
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
 * Las preguntas del cuestionario de la 3.1 por ciclo (V48, B4 del Dr. Mendoza): cualquier miembro las escribe, gerente,
 * supervisor o socio las aprueban o rechazan con motivo, editar una revisada la devuelve a pendiente, y las firmas de la
 * sub-fase dependen de ellas.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class PreguntaCuestionarioControllerTest {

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

	/** El operativo creó el proyecto (SENIOR); revisor es GERENTE; ventas y compras son ciclos del proyecto. */
	private record Escenario(
			Long proyectoId,
			Map<String, Long> fases,
			String tokenOperativo,
			String tokenRevisor,
			String tokenSocio,
			Long ventas,
			Long compras) {

		Long fase31() {
			return fases.get("3.1");
		}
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

	private Escenario armarEscenario() throws Exception {
		String tokenOperativo = token(crearUsuario("Ana Quispe", RolSistema.USUARIO));
		String crearJson = """
				{"nombre":"Auditoria %s","razonSocial":"Empresa","fechaInicio":"2026-11-01",\
				"fechaFin":"2027-06-30","horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-2","rolCreador":"SENIOR","miembros":[]}"""
				.formatted(UUID.randomUUID());
		String proyecto = mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + tokenOperativo)
						.contentType(MediaType.APPLICATION_JSON)
						.content(crearJson))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		Long proyectoId = ((Number) JsonPath.read(proyecto, "$.id")).longValue();

		Usuario revisor = crearUsuario("Bruno Gerente", RolSistema.USUARIO);
		Usuario socio = crearUsuario("Carla Socia", RolSistema.USUARIO);
		agregarMiembro(proyectoId, tokenOperativo, revisor, "GERENTE");
		agregarMiembro(proyectoId, tokenOperativo, socio, "SOCIO");

		Map<String, Long> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId).stream()
				.collect(Collectors.toMap(Fase::getCodigo, Fase::getId));
		return new Escenario(
				proyectoId,
				fases,
				tokenOperativo,
				token(revisor),
				token(socio),
				crearCiclo(proyectoId, tokenOperativo, "Ventas"),
				crearCiclo(proyectoId, tokenOperativo, "Compras"));
	}

	private void agregarMiembro(Long proyectoId, String token, Usuario usuario, String rol) throws Exception {
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"usuarioId\":%d,\"rol\":\"%s\"}".formatted(usuario.getId(), rol)))
				.andExpect(status().isCreated());
	}

	private Long crearCiclo(Long proyectoId, String token, String nombre) throws Exception {
		String ciclo = mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/ciclos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"" + nombre + "\"}"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(ciclo, "$.id")).longValue();
	}

	private ResultActions crear(Escenario e, Long faseId, Long cicloId, String texto) throws Exception {
		String ciclo = cicloId == null ? "" : "\"cicloId\":" + cicloId + ",";
		return mockMvc.perform(post("/api/v1/fases/" + faseId + "/preguntas-cuestionario")
				.header("Authorization", "Bearer " + e.tokenOperativo())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{" + ciclo + "\"texto\":\"" + texto + "\"}"));
	}

	/** Crea una pregunta y devuelve {id, version}. */
	private String[] pregunta(Escenario e, Long cicloId, String texto) throws Exception {
		String cuerpo = crear(e, e.fase31(), cicloId, texto)
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return new String[] {String.valueOf(((Number) JsonPath.read(cuerpo, "$.id")).longValue()), JsonPath.read(cuerpo, "$.version")};
	}

	private ResultActions revisar(String token, String id, String accion, String cuerpo) throws Exception {
		return mockMvc.perform(post("/api/v1/preguntas-cuestionario/" + id + "/" + accion)
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(cuerpo));
	}

	private ResultActions aprobar(String token, String[] p) throws Exception {
		return revisar(token, p[0], "aprobar", "{\"version\":\"" + p[1] + "\"}");
	}

	private ResultActions rechazar(String token, String[] p, String motivo) throws Exception {
		return revisar(token, p[0], "rechazar", "{\"motivo\":\"" + motivo + "\",\"version\":\"" + p[1] + "\"}");
	}

	private ResultActions editar(Escenario e, String[] p, String texto) throws Exception {
		return mockMvc.perform(put("/api/v1/preguntas-cuestionario/" + p[0])
				.header("Authorization", "Bearer " + e.tokenOperativo())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"texto\":\"" + texto + "\",\"version\":\"" + p[1] + "\"}"));
	}

	private ResultActions firmar(Long faseId, String accion, String token) throws Exception {
		return mockMvc.perform(post("/api/v1/fases/" + faseId + "/" + accion).header("Authorization", "Bearer " + token));
	}

	private static String version(ResultActions r) throws Exception {
		return JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.version");
	}

	@Test
	void unaPreguntaNuevaQuedaPendienteConSuCicloYPasaLaSubFaseAEnProceso() throws Exception {
		Escenario e = armarEscenario();
		crear(e, e.fase31(), e.ventas(), "  ¿Se concilian las ventas cada mes?  ")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.texto").value("¿Se concilian las ventas cada mes?"))
				.andExpect(jsonPath("$.estado").value("PENDIENTE"))
				.andExpect(jsonPath("$.cicloNombre").value("Ventas"))
				.andExpect(jsonPath("$.creadoPorNombre").value("Ana Quispe"))
				.andExpect(jsonPath("$.version").isNotEmpty());

		mockMvc.perform(get("/api/v1/fases/" + e.fase31() + "/preguntas-cuestionario")
						.header("Authorization", "Bearer " + e.tokenRevisor()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1));
		assertThat(faseRepository.findById(e.fase31()).orElseThrow().getEstado()).isEqualTo(EstadoFase.EN_PROCESO);
	}

	@Test
	void soloEnLa31ConUnCicloDelProyecto() throws Exception {
		Escenario e = armarEscenario();
		crear(e, e.fases().get("4.3"), e.ventas(), "¿Algo?")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("3.1")));
		crear(e, e.fase31(), null, "¿Algo?")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("cicloId")));
		crear(e, e.fase31(), e.ventas(), "  ").andExpect(status().isBadRequest());

		Escenario otro = armarEscenario();
		crear(e, e.fase31(), otro.ventas(), "¿Algo?")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("no es un ciclo de este proyecto")));
	}

	@Test
	void elRevisorApruebaYRechazaConMotivoYQuienLaEscribioSeEntera() throws Exception {
		Escenario e = armarEscenario();
		String[] a = pregunta(e, e.ventas(), "¿Se concilian las ventas?");
		String[] b = pregunta(e, e.ventas(), "¿Hay control?");

		aprobar(e.tokenRevisor(), a)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("APROBADA"))
				.andExpect(jsonPath("$.revisadoPorNombre").value("Bruno Gerente"))
				.andExpect(jsonPath("$.revisadoEn").isNotEmpty());

		revisar(e.tokenRevisor(), b[0], "rechazar", "{\"motivo\":\"  \",\"version\":\"" + b[1] + "\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("motivo")));
		rechazar(e.tokenSocio(), b, "Muy general: di qué control")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("RECHAZADA"))
				.andExpect(jsonPath("$.motivoRechazo").value("Muy general: di qué control"))
				.andExpect(jsonPath("$.revisadoPorNombre").value("Carla Socia"));

		String avisos = mockMvc.perform(get("/api/v1/notificaciones?size=50")
						.header("Authorization", "Bearer " + e.tokenOperativo()))
				.andReturn().getResponse().getContentAsString();
		assertThat(avisos).contains("Carla Socia rechazó una pregunta del cuestionario de Ventas (3.1): Muy general");
	}

	@Test
	void unOperativoNoRevisaYElAdministradorSoloMira() throws Exception {
		Escenario e = armarEscenario();
		String[] p = pregunta(e, e.ventas(), "¿Se concilian las ventas?");
		aprobar(e.tokenOperativo(), p).andExpect(status().isForbidden());

		String tokenAdmin = token(crearUsuario("Admin", RolSistema.ADMINISTRADOR));
		mockMvc.perform(get("/api/v1/fases/" + e.fase31() + "/preguntas-cuestionario")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk());
		aprobar(tokenAdmin, p).andExpect(status().isForbidden());
		// Una pregunta que no existe da 403, como una ajena: no se revela si existe.
		revisar(e.tokenRevisor(), "999999999", "aprobar", "{}").andExpect(status().isForbidden());
	}

	/** La revisión era sobre otro texto: editarlo la devuelve a pendiente. Guardar el mismo texto no la toca. */
	@Test
	void editarElTextoDeUnaRevisadaLaDevuelveAPendiente() throws Exception {
		Escenario e = armarEscenario();
		String[] p = pregunta(e, e.ventas(), "¿Se concilian las ventas?");
		p[1] = version(rechazar(e.tokenRevisor(), p, "Falta la frecuencia").andExpect(status().isOk()));

		p[1] = version(editar(e, p, "¿Se concilian las ventas?")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("RECHAZADA")));

		editar(e, p, "¿Se concilian las ventas cada mes?")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("PENDIENTE"))
				.andExpect(jsonPath("$.motivoRechazo").value(nullValue()))
				.andExpect(jsonPath("$.revisadoPor").value(nullValue()));
	}

	/** Sin comparar la versión se podría aprobar un texto que otro cambió un segundo antes. */
	@Test
	void aprobarConUnaVersionViejaDevuelve409() throws Exception {
		Escenario e = armarEscenario();
		String[] p = pregunta(e, e.ventas(), "¿Se concilian las ventas?");
		String vieja = p[1];
		p[1] = version(editar(e, p, "¿Se concilian las ventas cada semana?").andExpect(status().isOk()));
		aprobar(e.tokenRevisor(), new String[] {p[0], vieja})
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Conflicto de edición"));
		editar(e, new String[] {p[0], vieja}, "otro").andExpect(status().isConflict());
	}

	@Test
	void conRechazadasNoSePrepara() throws Exception {
		Escenario e = armarEscenario();
		pregunta(e, e.ventas(), "¿Pendiente?");
		String[] r = pregunta(e, e.compras(), "¿Rechazada?");
		rechazar(e.tokenRevisor(), r, "Ambigua").andExpect(status().isOk());

		firmar(e.fase31(), "preparar", e.tokenOperativo())
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Firma bloqueada"))
				.andExpect(jsonPath("$.detail").value(
						"No se puede marcar como preparada la sub-fase: en el cuestionario queda 1 pregunta rechazada "
								+ "(Compras: 1). Corrígela antes de entregarla a revisión."));
	}

	/** Las pendientes no impiden preparar (son lo que el revisor revisa después), pero sí revisar. */
	@Test
	void conPendientesSePreparaPeroNoSeRevisaHastaResolverlas() throws Exception {
		Escenario e = armarEscenario();
		String[] a = pregunta(e, e.ventas(), "¿Una?");
		String[] b = pregunta(e, e.ventas(), "¿Dos?");
		String[] c = pregunta(e, e.compras(), "¿Tres?");
		firmar(e.fase31(), "preparar", e.tokenOperativo()).andExpect(status().isOk());

		firmar(e.fase31(), "revisar", e.tokenRevisor())
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.detail").value(
						"No se puede marcar como revisada la sub-fase: en el cuestionario quedan 3 preguntas pendientes "
								+ "(Ventas: 2, Compras: 1)."));

		aprobar(e.tokenRevisor(), a).andExpect(status().isOk());
		aprobar(e.tokenRevisor(), b).andExpect(status().isOk());
		rechazar(e.tokenRevisor(), c, "Ambigua").andExpect(status().isOk());
		firmar(e.fase31(), "revisar", e.tokenRevisor())
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.detail").value(containsString("queda 1 pregunta rechazada (Compras: 1)")));

		// Si se rechazó por error, el revisor la aprueba directamente, con la versión que dejó el rechazo.
		String lista = mockMvc.perform(get("/api/v1/fases/" + e.fase31() + "/preguntas-cuestionario")
						.header("Authorization", "Bearer " + e.tokenRevisor()))
				.andReturn().getResponse().getContentAsString();
		aprobar(e.tokenRevisor(), new String[] {c[0], JsonPath.read(lista, "$[2].version")}).andExpect(status().isOk());
		firmar(e.fase31(), "revisar", e.tokenRevisor()).andExpect(status().isOk());
		firmar(e.fase31(), "aprobar", e.tokenSocio()).andExpect(status().isOk());
	}

	@Test
	void conPendientesNoSeApruebaUnaRevisada() throws Exception {
		Escenario e = armarEscenario();
		pregunta(e, e.ventas(), "¿Una?");
		// Revisada con una pendiente: solo puede pasar con datos de antes de V48 o puestos a mano.
		jdbcTemplate.update("UPDATE fase SET estado = 'REVISADO' WHERE id = ?", e.fase31());
		firmar(e.fase31(), "aprobar", e.tokenSocio())
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.detail").value(containsString("No se puede aprobar la sub-fase")));
		// Observar es la salida: no se bloquea.
		mockMvc.perform(post("/api/v1/fases/" + e.fase31() + "/observar")
						.header("Authorization", "Bearer " + e.tokenSocio())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"comentario\":\"Falta revisar las preguntas\"}"))
				.andExpect(status().isOk());
	}

	@Test
	void sinPreguntasLa31SeFirmaComoAntes() throws Exception {
		Escenario e = armarEscenario();
		firmar(e.fase31(), "preparar", e.tokenOperativo()).andExpect(status().isOk());
		firmar(e.fase31(), "revisar", e.tokenRevisor()).andExpect(status().isOk());
		firmar(e.fase31(), "aprobar", e.tokenSocio()).andExpect(status().isOk());
	}

	@Test
	void enUnaSubFaseRevisadaNoSeEscribeNiSeRevisa() throws Exception {
		Escenario e = armarEscenario();
		String[] p = pregunta(e, e.ventas(), "¿Una?");
		aprobar(e.tokenRevisor(), p).andExpect(status().isOk());
		firmar(e.fase31(), "preparar", e.tokenOperativo()).andExpect(status().isOk());
		firmar(e.fase31(), "revisar", e.tokenRevisor()).andExpect(status().isOk());

		crear(e, e.fase31(), e.ventas(), "¿Otra?").andExpect(status().isConflict());
		String actual = JsonPath.read(mockMvc.perform(get("/api/v1/fases/" + e.fase31() + "/preguntas-cuestionario")
								.header("Authorization", "Bearer " + e.tokenRevisor()))
						.andReturn().getResponse().getContentAsString(),
				"$[0].version");
		rechazar(e.tokenRevisor(), new String[] {p[0], actual}, "Ya no").andExpect(status().isConflict());
		mockMvc.perform(delete("/api/v1/preguntas-cuestionario/" + p[0]).header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(status().isConflict());
	}

	/** Borrar el ciclo borra sus preguntas; con la 3.1 revisada, no se puede: cambiaría lo revisado. */
	@Test
	void borrarUnCicloBorraSusPreguntasSalvoConLa31Revisada() throws Exception {
		Escenario e = armarEscenario();
		pregunta(e, e.compras(), "¿De compras?");
		mockMvc.perform(delete("/api/v1/ciclos/" + e.compras()).header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(status().isNoContent());
		assertThat(jdbcTemplate.queryForObject(
						"SELECT COUNT(*) FROM cuestionario_pregunta WHERE fase_id = ?", Long.class, e.fase31()))
				.isZero();

		String[] p = pregunta(e, e.ventas(), "¿De ventas?");
		aprobar(e.tokenRevisor(), p).andExpect(status().isOk());
		firmar(e.fase31(), "preparar", e.tokenOperativo()).andExpect(status().isOk());
		firmar(e.fase31(), "revisar", e.tokenRevisor()).andExpect(status().isOk());
		mockMvc.perform(delete("/api/v1/ciclos/" + e.ventas()).header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Ciclo en uso"))
				.andExpect(jsonPath("$.detail").value(
						"El ciclo «Ventas» tiene preguntas del cuestionario en la 3.1, que está revisada: no se puede eliminar."));

		// Un ciclo sin preguntas se sigue borrando aunque la 3.1 esté revisada.
		Long nomina = crearCiclo(e.proyectoId(), e.tokenOperativo(), "Nómina");
		mockMvc.perform(delete("/api/v1/ciclos/" + nomina).header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(status().isNoContent());
	}

	@Test
	void seListanEnElOrdenEnQueSeEscribieron() throws Exception {
		Escenario e = armarEscenario();
		for (String texto : List.of("¿Primera?", "¿Segunda?", "¿Tercera?")) {
			pregunta(e, e.ventas(), texto);
		}
		mockMvc.perform(get("/api/v1/fases/" + e.fase31() + "/preguntas-cuestionario")
						.header("Authorization", "Bearer " + e.tokenOperativo()))
				.andExpect(jsonPath("$[0].texto").value("¿Primera?"))
				.andExpect(jsonPath("$[2].texto").value("¿Tercera?"));
	}
}
