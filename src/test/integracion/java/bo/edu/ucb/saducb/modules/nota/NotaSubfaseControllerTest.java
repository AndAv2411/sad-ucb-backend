package bo.edu.ucb.saducb.modules.nota;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.common.FechasRazonables;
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
 * Notas y tareas por sub-fase (V49, B5 del Dr. Mendoza): solo las ven quien las escribe y quien las recibe; quien las
 * escribe las edita o las borra; quien las recibe las marca como listas; avisan a la campana; no son contenido de la
 * sub-fase; y «Mis tareas» junta las abiertas de cada persona.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class NotaSubfaseControllerTest {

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

	@Autowired
	private bo.edu.ucb.saducb.modules.nota.service.RecordatoriosDeNotas recordatorios;

	/** Ana creó el proyecto (SENIOR); Bruno es GERENTE y Carla SOCIA; Bruno tiene su id para ser destinatario. */
	private record Escenario(
			Map<String, Long> fases, String ana, Long anaId, String bruno, Long brunoId, String carla, Long carlaId) {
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
		Usuario ana = crearUsuario("Ana Quispe", RolSistema.USUARIO);
		String tokenAna = token(ana);
		String proyecto = mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + tokenAna)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"nombre":"Auditoria %s","razonSocial":"Empresa","fechaInicio":"2026-11-01",\
								"fechaFin":"2027-06-30","horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-2","rolCreador":"SENIOR","miembros":[]}"""
								.formatted(UUID.randomUUID())))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		Long proyectoId = ((Number) JsonPath.read(proyecto, "$.id")).longValue();
		Usuario bruno = crearUsuario("Bruno Gerente", RolSistema.USUARIO);
		Usuario carla = crearUsuario("Carla Socia", RolSistema.USUARIO);
		String tokenBruno = token(bruno);
		// Ana suma al gerente y el gerente al socio: un rol de dirección lo da la dirección (ReglasDeMiembros).
		sumar(proyectoId, tokenAna, bruno, "GERENTE");
		sumar(proyectoId, tokenBruno, carla, "SOCIO");
		Map<String, Long> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId).stream()
				.collect(Collectors.toMap(Fase::getCodigo, Fase::getId));
		return new Escenario(fases, tokenAna, ana.getId(), tokenBruno, bruno.getId(), token(carla), carla.getId());
	}

	private void sumar(Long proyectoId, String token, Usuario usuario, String rol) throws Exception {
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"usuarioId\":%d,\"rol\":\"%s\"}".formatted(usuario.getId(), rol)))
				.andExpect(status().isCreated());
	}

	private ResultActions escribir(String token, Long faseId, Long para, String texto, String fecha) throws Exception {
		String destinatario = para == null ? "" : "\"destinatarioId\":" + para + ",";
		String limite = fecha == null ? "" : ",\"fechaLimite\":\"" + fecha + "\"";
		return mockMvc.perform(post("/api/v1/fases/" + faseId + "/notas")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{" + destinatario + "\"texto\":\"" + texto + "\"" + limite + "}"));
	}

	private String[] nota(String token, Long faseId, Long para, String texto, String fecha) throws Exception {
		String cuerpo = escribir(token, faseId, para, texto, fecha)
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return new String[] {String.valueOf(((Number) JsonPath.read(cuerpo, "$.id")).longValue()), JsonPath.read(cuerpo, "$.version")};
	}

	private ResultActions listar(String token, Long faseId) throws Exception {
		return mockMvc.perform(get("/api/v1/fases/" + faseId + "/notas").header("Authorization", "Bearer " + token));
	}

	private String avisos(String token) throws Exception {
		return mockMvc.perform(get("/api/v1/notificaciones?size=50").header("Authorization", "Bearer " + token))
				.andReturn().getResponse().getContentAsString();
	}

	@Test
	void unaNotaParaOtroLaVenSoloLosDosYLeLlegaElAviso() throws Exception {
		Escenario e = armarEscenario();
		// Fechas relativas a hoy: una fija dejaría de valer al pasar, porque la fecha límite va de hoy en adelante.
		String limite = FechasRazonables.hoy().plusDays(20).toString();
		escribir(e.ana(), e.fases().get("1.1"), e.brunoId(), "Revisa el marco regulatorio antes del viernes", limite)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.autorNombre").value("Ana Quispe"))
				.andExpect(jsonPath("$.destinatarioNombre").value("Bruno Gerente"))
				.andExpect(jsonPath("$.fechaLimite").value(limite))
				.andExpect(jsonPath("$.lista").value(false))
				.andExpect(jsonPath("$.escritaPorMi").value(true))
				.andExpect(jsonPath("$.paraMi").value(false));

		listar(e.ana(), e.fases().get("1.1")).andExpect(jsonPath("$.length()").value(1));
		listar(e.bruno(), e.fases().get("1.1"))
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].paraMi").value(true))
				.andExpect(jsonPath("$[0].escritaPorMi").value(false));
		// Ni el resto del equipo ni el administrador.
		listar(e.carla(), e.fases().get("1.1")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
		String admin = token(crearUsuario("Admin", RolSistema.ADMINISTRADOR));
		listar(admin, e.fases().get("1.1")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));

		assertThat(avisos(e.bruno()))
				.contains("Ana Quispe te dejó una nota en la sub-fase 1.1: «Revisa el marco regulatorio antes del viernes»");
		assertThat(avisos(e.ana())).doesNotContain("te dejó una nota");
	}

	@Test
	void unaNotaParaUnoMismoNoAvisa() throws Exception {
		Escenario e = armarEscenario();
		escribir(e.ana(), e.fases().get("1.2"), e.anaId(), "Acordarme de la NIA 315", null)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.escritaPorMi").value(true))
				.andExpect(jsonPath("$.paraMi").value(true))
				.andExpect(jsonPath("$.fechaLimite").doesNotExist());
		assertThat(avisos(e.ana())).doesNotContain("te dejó una nota");
	}

	@Test
	void validaElDestinatarioElTextoYLaFecha() throws Exception {
		Escenario e = armarEscenario();
		Long fase = e.fases().get("1.1");
		escribir(e.ana(), fase, null, "Algo", null)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("destinatarioId")));
		Long ajeno = crearUsuario("Alguien de afuera", RolSistema.USUARIO).getId();
		escribir(e.ana(), fase, ajeno, "Algo", null)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("no es un miembro de este proyecto")));
		escribir(e.ana(), fase, e.brunoId(), "  ", null).andExpect(status().isBadRequest());
		escribir(e.ana(), fase, e.brunoId(), "Algo", "1999-12-31")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("La fecha límite")));
	}

	/**
	 * La fecha límite va de hoy en adelante (pedido del autor, 2026-10-13). Una nota que ya venció se sigue pudiendo
	 * editar sin tocar su fecha; lo que no se puede es ponerle otra fecha pasada.
	 */
	@Test
	void laFechaLimiteVaDeHoyEnAdelanteSalvoLaQueYaTenia() throws Exception {
		Escenario e = armarEscenario();
		Long fase = e.fases().get("1.1");
		java.time.LocalDate hoy = FechasRazonables.hoy();
		escribir(e.ana(), fase, e.brunoId(), "Para ayer", hoy.minusDays(1).toString())
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("La fecha límite no puede ser anterior a hoy")));
		String[] n = nota(e.ana(), fase, e.brunoId(), "Para hoy", hoy.toString());

		// La nota venció (se simula moviendo su fecha a ayer, como si hubiera pasado un día).
		jdbcTemplate.update("UPDATE nota_subfase SET fecha_limite = ? WHERE id = ?", hoy.minusDays(1), Long.valueOf(n[0]));
		String version = JsonPath.read(listar(e.ana(), fase).andReturn().getResponse().getContentAsString(), "$[0].version");
		String cuerpo = "{\"texto\":\"%s\",\"fechaLimite\":\"%s\",\"version\":\"%s\"}";
		mockMvc.perform(put("/api/v1/notas/" + n[0]).header("Authorization", "Bearer " + e.ana())
						.contentType(MediaType.APPLICATION_JSON)
						.content(cuerpo.formatted("Otra fecha pasada", hoy.minusDays(2), version)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("no puede ser anterior a hoy")));
		mockMvc.perform(put("/api/v1/notas/" + n[0]).header("Authorization", "Bearer " + e.ana())
						.contentType(MediaType.APPLICATION_JSON)
						.content(cuerpo.formatted("Solo cambia el texto", hoy.minusDays(1), version)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.texto").value("Solo cambia el texto"))
				.andExpect(jsonPath("$.fechaLimite").value(hoy.minusDays(1).toString()));
	}

	@Test
	void soloQuienLaEscribioLaEditaOLaBorra() throws Exception {
		Escenario e = armarEscenario();
		Long fase = e.fases().get("2.1");
		String[] n = nota(e.ana(), fase, e.brunoId(), "Primera versión", null);
		String limite = FechasRazonables.hoy().plusDays(30).toString();
		String cuerpo = "{\"texto\":\"%s\",\"fechaLimite\":\"" + limite + "\",\"version\":\"%s\"}";

		mockMvc.perform(put("/api/v1/notas/" + n[0]).header("Authorization", "Bearer " + e.bruno())
						.contentType(MediaType.APPLICATION_JSON).content(cuerpo.formatted("Cambio de Bruno", n[1])))
				.andExpect(status().isForbidden());
		// A quien no la escribió ni la recibió, la nota no existe.
		mockMvc.perform(put("/api/v1/notas/" + n[0]).header("Authorization", "Bearer " + e.carla())
						.contentType(MediaType.APPLICATION_JSON).content(cuerpo.formatted("Cambio de Carla", n[1])))
				.andExpect(status().isNotFound());

		mockMvc.perform(put("/api/v1/notas/" + n[0]).header("Authorization", "Bearer " + e.ana())
						.contentType(MediaType.APPLICATION_JSON).content(cuerpo.formatted("  Segunda versión  ", n[1])))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.texto").value("Segunda versión"))
				.andExpect(jsonPath("$.fechaLimite").value(limite));
		mockMvc.perform(put("/api/v1/notas/" + n[0]).header("Authorization", "Bearer " + e.ana())
						.contentType(MediaType.APPLICATION_JSON).content(cuerpo.formatted("Con versión vieja", n[1])))
				.andExpect(status().isConflict());

		mockMvc.perform(delete("/api/v1/notas/" + n[0]).header("Authorization", "Bearer " + e.bruno()))
				.andExpect(status().isForbidden());
		mockMvc.perform(delete("/api/v1/notas/" + n[0]).header("Authorization", "Bearer " + e.ana()))
				.andExpect(status().isNoContent());
		listar(e.bruno(), fase).andExpect(jsonPath("$.length()").value(0));
	}

	@Test
	void soloQuienLaRecibioLaMarcaComoListaYQuienLaEscribioSeEntera() throws Exception {
		Escenario e = armarEscenario();
		String[] n = nota(e.ana(), e.fases().get("4.1"), e.brunoId(), "Revisa la materialidad", null);

		mockMvc.perform(post("/api/v1/notas/" + n[0] + "/lista").header("Authorization", "Bearer " + e.ana()))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/api/v1/notas/" + n[0] + "/lista").header("Authorization", "Bearer " + e.bruno()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.lista").value(true))
				.andExpect(jsonPath("$.listaEn").isNotEmpty());
		// Marcarla otra vez no vuelve a avisar.
		mockMvc.perform(post("/api/v1/notas/" + n[0] + "/lista").header("Authorization", "Bearer " + e.bruno()))
				.andExpect(status().isOk());
		String avisosAna = avisos(e.ana());
		assertThat(avisosAna).contains("Bruno Gerente marcó como lista tu nota en la sub-fase 4.1: «Revisa la materialidad»");
		assertThat(avisosAna.split("marcó como lista", -1)).hasSize(2);

		mockMvc.perform(delete("/api/v1/notas/" + n[0] + "/lista").header("Authorization", "Bearer " + e.bruno()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.lista").value(false))
				.andExpect(jsonPath("$.listaEn").doesNotExist());
	}

	/** No son contenido: se escriben y se marcan con la sub-fase aprobada, y no pasan una «Por iniciar» a «En proceso». */
	@Test
	void noSonContenidoDeLaSubFase() throws Exception {
		Escenario e = armarEscenario();
		Long aprobada = e.fases().get("1.1");
		jdbcTemplate.update("UPDATE fase SET estado = 'APROBADO' WHERE id = ?", aprobada);
		String[] n = nota(e.carla(), aprobada, e.brunoId(), "Archivar los papeles", null);
		mockMvc.perform(post("/api/v1/notas/" + n[0] + "/lista").header("Authorization", "Bearer " + e.bruno()))
				.andExpect(status().isOk());
		assertThat(faseRepository.findById(aprobada).orElseThrow().getEstado()).isEqualTo(EstadoFase.APROBADO);

		Long porIniciar = e.fases().get("5.1");
		nota(e.ana(), porIniciar, e.anaId(), "Empezar por acá", null);
		assertThat(faseRepository.findById(porIniciar).orElseThrow().getEstado()).isNull();
	}

	@Test
	void misTareasJuntaLasAbiertasQueRecibiPrimeroLasQueVencenAntes() throws Exception {
		Escenario e = armarEscenario();
		// Relativas a hoy (2026-11-11): con fechas fijas, la prueba dejó de pasar cuando «Vence antes» quedó en el pasado.
		java.time.LocalDate hoy = bo.edu.ucb.saducb.common.FechasRazonables.hoy();
		nota(e.ana(), e.fases().get("1.1"), e.brunoId(), "Sin fecha", null);
		nota(e.carla(), e.fases().get("4.3"), e.brunoId(), "Vence después", hoy.plusDays(30).toString());
		nota(e.ana(), e.fases().get("2.2"), e.brunoId(), "Vence antes", hoy.plusDays(1).toString());
		String[] lista = nota(e.ana(), e.fases().get("3.1"), e.brunoId(), "Ya hecha", null);
		mockMvc.perform(post("/api/v1/notas/" + lista[0] + "/lista").header("Authorization", "Bearer " + e.bruno()))
				.andExpect(status().isOk());
		nota(e.bruno(), e.fases().get("1.1"), e.anaId(), "Para Ana", null);

		mockMvc.perform(get("/api/v1/notas/mias").header("Authorization", "Bearer " + e.bruno()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(3))
				.andExpect(jsonPath("$[0].texto").value("Vence antes"))
				.andExpect(jsonPath("$[0].faseCodigo").value("2.2"))
				.andExpect(jsonPath("$[0].proyectoNombre").value(containsString("Auditoria")))
				.andExpect(jsonPath("$[1].texto").value("Vence después"))
				.andExpect(jsonPath("$[1].autorNombre").value("Carla Socia"))
				.andExpect(jsonPath("$[2].texto").value("Sin fecha"));
		mockMvc.perform(get("/api/v1/notas/mias").header("Authorization", "Bearer " + e.carla()))
				.andExpect(jsonPath("$.length()").value(0));
	}

	// --- Recordatorios de la fecha límite (V50) ------------------------------------------------------------------

	private void abrirLaAplicacion(String token) throws Exception {
		mockMvc.perform(get("/api/v1/dashboard").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
	}

	private static int veces(String texto, String buscado) {
		return texto.split(java.util.regex.Pattern.quote(buscado), -1).length - 1;
	}

	/** Un día antes y el mismo día, una sola vez cada uno, al abrir la aplicación; del sistema, no de una persona. */
	@Test
	void alAbrirLaAplicacionLlegaElRecordatorioDeLoQueVenceManianaYHoyUnaSolaVez() throws Exception {
		Escenario e = armarEscenario();
		String hoy = bo.edu.ucb.saducb.common.FechasRazonables.hoy().toString();
		String manana = bo.edu.ucb.saducb.common.FechasRazonables.hoy().plusDays(1).toString();
		String pasado = bo.edu.ucb.saducb.common.FechasRazonables.hoy().plusDays(2).toString();
		nota(e.ana(), e.fases().get("1.1"), e.brunoId(), "Revisar el entorno", manana);
		nota(e.carla(), e.fases().get("4.1"), e.brunoId(), "Cerrar la materialidad", hoy);
		nota(e.ana(), e.fases().get("4.3"), e.brunoId(), "Todavía falta", pasado);
		String[] lista = nota(e.ana(), e.fases().get("2.1"), e.brunoId(), "Ya hecha", hoy);
		mockMvc.perform(post("/api/v1/notas/" + lista[0] + "/lista").header("Authorization", "Bearer " + e.bruno()))
				.andExpect(status().isOk());

		abrirLaAplicacion(e.bruno());
		abrirLaAplicacion(e.bruno());
		String avisos = avisos(e.bruno());
		assertThat(veces(avisos, "Recordatorio: tu pendiente «Revisar el entorno» vence mañana (sub-fase 1.1).")).isEqualTo(1);
		assertThat(veces(avisos, "Recordatorio: tu pendiente «Cerrar la materialidad» vence hoy (sub-fase 4.1).")).isEqualTo(1);
		assertThat(avisos).doesNotContain("«Todavía falta» vence").doesNotContain("«Ya hecha» vence");
		// Del sistema: sin actor, aunque se haya generado durante la petición de Bruno.
		java.util.List<Object> actores = JsonPath.read(avisos, "$.content[?(@.mensaje =~ /Recordatorio.*/)].actorNombre");
		assertThat(actores).hasSize(2).containsOnlyNulls();
	}

	@Test
	void unaNotaPersonalTambienSeRecuerdaYCambiarLaFechaVuelveARecordarla() throws Exception {
		Escenario e = armarEscenario();
		String hoy = bo.edu.ucb.saducb.common.FechasRazonables.hoy().toString();
		String manana = bo.edu.ucb.saducb.common.FechasRazonables.hoy().plusDays(1).toString();
		String[] n = nota(e.ana(), e.fases().get("1.2"), e.anaId(), "Leer la NIA 315", manana);
		abrirLaAplicacion(e.ana());
		assertThat(veces(avisos(e.ana()), "«Leer la NIA 315» vence mañana")).isEqualTo(1);

		// Se adelanta la fecha a hoy: llega el de hoy. Y el de mañana no se repite.
		String version = JsonPath.read(listar(e.ana(), e.fases().get("1.2")).andReturn().getResponse().getContentAsString(), "$[0].version");
		mockMvc.perform(put("/api/v1/notas/" + n[0]).header("Authorization", "Bearer " + e.ana())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"texto\":\"Leer la NIA 315\",\"fechaLimite\":\"%s\",\"version\":\"%s\"}".formatted(hoy, version)))
				.andExpect(status().isOk());
		abrirLaAplicacion(e.ana());
		String avisos = avisos(e.ana());
		assertThat(veces(avisos, "«Leer la NIA 315» vence hoy")).isEqualTo(1);
		assertThat(veces(avisos, "«Leer la NIA 315» vence mañana")).isEqualTo(1);
	}

	/** Anotar el recordatorio no cambia la versión: quien la estaba editando no se lleva un «Conflicto de edición». */
	@Test
	void elRecordatorioNoCambiaLaVersionDeLaNota() throws Exception {
		Escenario e = armarEscenario();
		String manana = bo.edu.ucb.saducb.common.FechasRazonables.hoy().plusDays(1).toString();
		String[] n = nota(e.ana(), e.fases().get("1.1"), e.brunoId(), "Algo", manana);
		abrirLaAplicacion(e.bruno());
		mockMvc.perform(put("/api/v1/notas/" + n[0]).header("Authorization", "Bearer " + e.ana())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"texto\":\"Algo más\",\"fechaLimite\":\"%s\",\"version\":\"%s\"}".formatted(manana, n[1])))
				.andExpect(status().isOk());
	}

	/** Dos peticiones a la vez (dos pestañas): el recordatorio llega una sola vez (revisión de código, 2026-10-06). */
	@Test
	void dosPeticionesALaVezMandanUnSoloRecordatorio() throws Exception {
		Escenario e = armarEscenario();
		String hoy = bo.edu.ucb.saducb.common.FechasRazonables.hoy().toString();
		nota(e.ana(), e.fases().get("1.1"), e.brunoId(), "Cerrar el entorno", hoy);
		var largada = new java.util.concurrent.CountDownLatch(1);
		var hilos = java.util.concurrent.Executors.newFixedThreadPool(2);
		try {
			var tareas = java.util.stream.IntStream.range(0, 2)
					.mapToObj(i -> hilos.submit(() -> {
						largada.await();
						return recordatorios.recordar(e.brunoId());
					}))
					.toList();
			largada.countDown();
			int mandados = 0;
			for (var t : tareas) {
				mandados += t.get();
			}
			assertThat(mandados).isEqualTo(1);
		} finally {
			hilos.shutdown();
		}
		assertThat(veces(avisos(e.bruno()), "«Cerrar el entorno» vence hoy")).isEqualTo(1);
	}

	/** Quien salió del proyecto ya no toca sus notas de ahí: para él no existen, como en «Mis tareas». */
	@Test
	void quienSalioDelProyectoYaNoTocaSusNotas() throws Exception {
		Escenario e = armarEscenario();
		String[] n = nota(e.ana(), e.fases().get("1.1"), e.brunoId(), "Revisar algo", null);
		jdbcTemplate.update(
				"DELETE FROM proyecto_miembro WHERE usuario_id = ? AND proyecto_id = (SELECT proyecto_id FROM fase WHERE id = ?)",
				e.brunoId(), e.fases().get("1.1"));
		mockMvc.perform(post("/api/v1/notas/" + n[0] + "/lista").header("Authorization", "Bearer " + e.bruno()))
				.andExpect(status().isNotFound());
		// Quien la escribió y sigue en el proyecto, sí.
		mockMvc.perform(delete("/api/v1/notas/" + n[0]).header("Authorization", "Bearer " + e.ana()))
				.andExpect(status().isNoContent());
	}

	// --- Devolver y reasignar (V51) ------------------------------------------------------------------------------

	private ResultActions cambiar(String token, String accion, String id, String cuerpo) throws Exception {
		return mockMvc.perform(post("/api/v1/notas/" + id + "/" + accion)
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content(cuerpo));
	}

	private String versionDe(String token, Long faseId, String id) throws Exception {
		String lista = listar(token, faseId).andReturn().getResponse().getContentAsString();
		List<String> versiones = JsonPath.read(lista, "$[?(@.id == " + id + ")].version");
		return versiones.get(0);
	}

	@Test
	void quienLaEscribioDevuelveUnaTareaListaConMotivoYQuienLaTieneSeEntera() throws Exception {
		Escenario e = armarEscenario();
		Long fase = e.fases().get("1.1");
		String[] n = nota(e.ana(), fase, e.brunoId(), "Completar el marco regulatorio", null);
		// Abierta todavía: no hay nada que devolver.
		cambiar(e.ana(), "devolver", n[0], "{\"motivo\":\"Falta la ASFI\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("marcó como listo")));
		mockMvc.perform(post("/api/v1/notas/" + n[0] + "/lista").header("Authorization", "Bearer " + e.bruno()))
				.andExpect(status().isOk());

		cambiar(e.ana(), "devolver", n[0], "{\"motivo\":\"  \"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("motivo")));
		cambiar(e.bruno(), "devolver", n[0], "{\"motivo\":\"No\"}").andExpect(status().isForbidden());

		cambiar(e.ana(), "devolver", n[0], "{\"motivo\":\"Falta la circular de la ASFI\",\"version\":\"" + versionDe(e.ana(), fase, n[0]) + "\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.lista").value(false))
				.andExpect(jsonPath("$.destinatarioNombre").value("Bruno Gerente"))
				.andExpect(jsonPath("$.historial.length()").value(1))
				.andExpect(jsonPath("$.historial[0].tipo").value("DEVUELTA"))
				.andExpect(jsonPath("$.historial[0].motivo").value("Falta la circular de la ASFI"))
				.andExpect(jsonPath("$.historial[0].actorNombre").value("Ana Quispe"));
		assertThat(avisos(e.bruno())).contains(
				"Ana Quispe devolvió tu pendiente «Completar el marco regulatorio» (sub-fase 1.1). Motivo: Falta la circular de la ASFI");
		// Vuelve a estar en «Mis tareas» de Bruno, con su historial.
		mockMvc.perform(get("/api/v1/notas/mias").header("Authorization", "Bearer " + e.bruno()))
				.andExpect(jsonPath("$[0].historial[0].motivo").value("Falta la circular de la ASFI"));
	}

	@Test
	void unaNotaPersonalNoSeDevuelve() throws Exception {
		Escenario e = armarEscenario();
		String[] n = nota(e.ana(), e.fases().get("1.2"), e.anaId(), "Leer la NIA 315", null);
		mockMvc.perform(post("/api/v1/notas/" + n[0] + "/lista").header("Authorization", "Bearer " + e.ana()))
				.andExpect(status().isOk());
		cambiar(e.ana(), "devolver", n[0], "{\"motivo\":\"Otra vez\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("se reabre")));
	}

	/** Devolverla y pasarla a otra persona de una vez: la anterior deja de verla. */
	@Test
	void devolverYPasarlaAOtraPersona() throws Exception {
		Escenario e = armarEscenario();
		Long fase = e.fases().get("4.1");
		String[] n = nota(e.ana(), fase, e.brunoId(), "Revisar la materialidad", null);
		mockMvc.perform(post("/api/v1/notas/" + n[0] + "/lista").header("Authorization", "Bearer " + e.bruno()))
				.andExpect(status().isOk());
		cambiar(e.ana(), "devolver", n[0], "{\"motivo\":\"Mejor la ve Carla\",\"destinatarioId\":" + e.carlaId() + "}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.destinatarioNombre").value("Carla Socia"))
				.andExpect(jsonPath("$.lista").value(false));
		listar(e.bruno(), fase).andExpect(jsonPath("$.length()").value(0));
		listar(e.carla(), fase).andExpect(jsonPath("$.length()").value(1));
		assertThat(avisos(e.carla())).contains("Ana Quispe te devolvió y pasó un pendiente en la sub-fase 4.1: «Revisar la materialidad». Motivo: Mejor la ve Carla");
		assertThat(avisos(e.bruno())).contains("Ana Quispe reasignó a Carla Socia el pendiente «Revisar la materialidad» de la sub-fase 4.1.");
	}

	@Test
	void reasignarPasaLaTareaYLaAnteriorDejaDeVerla() throws Exception {
		Escenario e = armarEscenario();
		Long fase = e.fases().get("2.1");
		String[] n = nota(e.ana(), fase, e.brunoId(), "Definir el alcance", null);

		cambiar(e.bruno(), "reasignar", n[0], "{\"destinatarioId\":" + e.carlaId() + "}").andExpect(status().isForbidden());
		cambiar(e.ana(), "reasignar", n[0], "{\"destinatarioId\":" + e.brunoId() + "}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("ya es de esa persona")));
		Long ajeno = crearUsuario("Alguien de afuera", RolSistema.USUARIO).getId();
		cambiar(e.ana(), "reasignar", n[0], "{\"destinatarioId\":" + ajeno + "}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("no es un miembro")));
		cambiar(e.ana(), "reasignar", n[0], "{}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("destinatarioId")));

		cambiar(e.ana(), "reasignar", n[0], "{\"destinatarioId\":" + e.carlaId() + ",\"motivo\":\"Bruno está con la 4.3\",\"version\":\"" + n[1] + "\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.destinatarioNombre").value("Carla Socia"))
				.andExpect(jsonPath("$.historial[0].tipo").value("REASIGNADA"))
				.andExpect(jsonPath("$.historial[0].deNombre").value("Bruno Gerente"))
				.andExpect(jsonPath("$.historial[0].aNombre").value("Carla Socia"));
		// La versión cambió: con la vieja, 409.
		cambiar(e.ana(), "reasignar", n[0], "{\"destinatarioId\":" + e.brunoId() + ",\"version\":\"" + n[1] + "\"}")
				.andExpect(status().isConflict());

		listar(e.bruno(), fase).andExpect(jsonPath("$.length()").value(0));
		mockMvc.perform(post("/api/v1/notas/" + n[0] + "/lista").header("Authorization", "Bearer " + e.bruno()))
				.andExpect(status().isNotFound());
		listar(e.carla(), fase).andExpect(jsonPath("$[0].paraMi").value(true));
		assertThat(avisos(e.carla())).contains("Ana Quispe te reasignó un pendiente en la sub-fase 2.1: «Definir el alcance». Motivo: Bruno está con la 4.3");
		assertThat(avisos(e.bruno())).contains("Ana Quispe reasignó a Carla Socia el pendiente «Definir el alcance» de la sub-fase 2.1.");
	}

	/** Los recordatorios empiezan de nuevo para la persona nueva, aunque la anterior ya los hubiera recibido. */
	@Test
	void alReasignarLosRecordatoriosEmpiezanDeNuevo() throws Exception {
		Escenario e = armarEscenario();
		String hoy = bo.edu.ucb.saducb.common.FechasRazonables.hoy().toString();
		String[] n = nota(e.ana(), e.fases().get("1.1"), e.brunoId(), "Cerrar el entorno", hoy);
		abrirLaAplicacion(e.bruno());
		assertThat(veces(avisos(e.bruno()), "«Cerrar el entorno» vence hoy")).isEqualTo(1);

		cambiar(e.ana(), "reasignar", n[0], "{\"destinatarioId\":" + e.carlaId() + "}").andExpect(status().isOk());
		abrirLaAplicacion(e.carla());
		assertThat(veces(avisos(e.carla()), "«Cerrar el entorno» vence hoy")).isEqualTo(1);
	}

	@Test
	void quienNoEsMiembroNoEscribe() throws Exception {
		Escenario e = armarEscenario();
		String ajeno = token(crearUsuario("Alguien de afuera", RolSistema.USUARIO));
		escribir(ajeno, e.fases().get("1.1"), e.brunoId(), "Hola", null).andExpect(status().isForbidden());
		String admin = token(crearUsuario("Admin", RolSistema.ADMINISTRADOR));
		escribir(admin, e.fases().get("1.1"), e.brunoId(), "Hola", null).andExpect(status().isForbidden());
	}
}
