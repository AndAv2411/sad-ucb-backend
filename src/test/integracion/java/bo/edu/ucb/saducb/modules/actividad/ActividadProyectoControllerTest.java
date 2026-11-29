package bo.edu.ucb.saducb.modules.actividad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * La bitácora del proyecto (V59, pedido del autor del 2026-10-09): lo esencial del trabajo, a la vista de todo el
 * equipo y del administrador; en la misma transacción que la operación; las preguntas de la 3.1 solo acá, y el banco
 * del administrador en la bitácora del sistema. Los archivos, el muestreo y la IA se prueban en sus propios tests.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ActividadProyectoControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private FaseRepository faseRepository;

	/**
	 * Ana (SENIOR) creó el proyecto y sumó a Bruno como GERENTE, que sumó a Carla como SOCIA; Diego entró por invitación
	 * y se fue.
	 */
	private record Escenario(Long proyectoId, Long fase31, String ana, String bruno, Long brunoId) {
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

	private ResultActions enviar(String metodo, String url, String token, String cuerpo) throws Exception {
		var peticion = switch (metodo) {
			case "PUT" -> put(url);
			case "DELETE" -> delete(url);
			default -> post(url);
		};
		peticion.header("Authorization", "Bearer " + token);
		if (cuerpo != null) {
			peticion.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
		}
		return mockMvc.perform(peticion);
	}

	private static Long id(ResultActions r) throws Exception {
		return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	private static String version(ResultActions r) throws Exception {
		return JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.version");
	}

	/** Un recorrido por la API con una operación de cada grupo que se prueba acá. */
	private Escenario armarEscenario() throws Exception {
		Usuario ana = crearUsuario("Ana Quispe", RolSistema.USUARIO);
		Usuario bruno = crearUsuario("Bruno Gerente", RolSistema.USUARIO);
		Usuario carla = crearUsuario("Carla Socia", RolSistema.USUARIO);
		Usuario diego = crearUsuario("Diego Junior", RolSistema.USUARIO);
		String tAna = token(ana);
		String tBruno = token(bruno);

		Long proyectoId = id(enviar("POST", "/api/v1/proyectos", tAna, """
				{"nombre":"Auditoria %s","razonSocial":"Empresa","fechaInicio":"2026-11-01","fechaFin":"2027-06-30",\
				"horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-2","rolCreador":"SENIOR","miembros":[]}"""
				.formatted(UUID.randomUUID())).andExpect(status().isCreated()));
		Map<String, Long> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId).stream()
				.collect(Collectors.toMap(Fase::getCodigo, Fase::getId));
		Long fase31 = fases.get("3.1");
		String miembros = "/api/v1/proyectos/" + proyectoId + "/miembros";
		enviar("POST", miembros, tAna, "{\"usuarioId\":%d,\"rol\":\"GERENTE\"}".formatted(bruno.getId()))
				.andExpect(status().isCreated());
		// Al socio lo suma el gerente: un rol de dirección lo da la dirección (ReglasDeMiembros).
		enviar("POST", miembros, tBruno, "{\"usuarioId\":%d,\"rol\":\"SOCIO\"}".formatted(carla.getId()))
				.andExpect(status().isCreated());

		Long ventas = id(enviar("POST", "/api/v1/proyectos/" + proyectoId + "/ciclos", tAna, "{\"nombre\":\"Ventas\"}")
				.andExpect(status().isCreated()));
		enviar("PUT", "/api/v1/ciclos/" + ventas, tAna, "{\"nombre\":\"Ventas y cobranzas\"}").andExpect(status().isOk());

		// Una pregunta con salto de línea y comillas: el detalle es JSONB y no se puede romper.
		String preguntas = "/api/v1/fases/" + fase31 + "/preguntas-cuestionario";
		ResultActions escrita = enviar("POST", preguntas, tAna,
				"{\"cicloId\":%d,\"texto\":\"¿Se concilian\\nlas \\\"ventas\\\"?\"}".formatted(ventas))
				.andExpect(status().isCreated());
		Long preguntaId = id(escrita);
		ResultActions rechazada = enviar("POST", "/api/v1/preguntas-cuestionario/" + preguntaId + "/rechazar", tBruno,
				"{\"motivo\":\"Muy general\",\"version\":\"%s\"}".formatted(version(escrita))).andExpect(status().isOk());
		ResultActions editada = enviar("PUT", "/api/v1/preguntas-cuestionario/" + preguntaId, tAna,
				"{\"texto\":\"¿Se concilian las ventas cada mes?\",\"version\":\"%s\"}".formatted(version(rechazada)))
				.andExpect(status().isOk());

		// Preparar con una pendiente se puede; revisar no (409): esa firma fallida no deja entrada.
		enviar("POST", "/api/v1/fases/" + fase31 + "/preparar", tAna, null).andExpect(status().isOk());
		enviar("POST", "/api/v1/fases/" + fase31 + "/revisar", tBruno, null).andExpect(status().isConflict());
		enviar("POST", "/api/v1/fases/" + fase31 + "/observar", tBruno, "{\"comentario\":\"Falta el ciclo de compras.\\nY la nómina.\"}")
				.andExpect(status().isOk());
		enviar("POST", "/api/v1/preguntas-cuestionario/" + preguntaId + "/aprobar", tBruno,
				"{\"version\":\"%s\"}".formatted(version(editada))).andExpect(status().isOk());

		Long sinCiclo = id(enviar("POST", preguntas, tAna, "{\"texto\":\"¿Se archivan las actas?\"}")
				.andExpect(status().isCreated()));
		enviar("DELETE", "/api/v1/preguntas-cuestionario/" + sinCiclo, tAna, null).andExpect(status().isNoContent());

		Long hallazgo = id(enviar("POST", "/api/v1/proyectos/" + proyectoId + "/hallazgos", tAna,
				"{\"condicion\":\"Las facturas no se numeran.\"}").andExpect(status().isCreated()));
		enviar("DELETE", "/api/v1/hallazgos/" + hallazgo, tAna, null).andExpect(status().isNoContent());

		Long invitacion = id(enviar("POST", "/api/v1/proyectos/" + proyectoId + "/invitaciones", tBruno,
				"{\"email\":\"%s\",\"rol\":\"JUNIOR\"}".formatted(diego.getEmail())).andExpect(status().isCreated()));
		enviar("POST", "/api/v1/invitaciones/" + invitacion + "/aceptar", token(diego), null).andExpect(status().isOk());
		enviar("PUT", miembros + "/" + diego.getId(), tBruno, "{\"rol\":\"SENIOR\"}").andExpect(status().isOk());
		enviar("DELETE", miembros + "/" + diego.getId(), tBruno, null).andExpect(status().isNoContent());

		return new Escenario(proyectoId, fase31, tAna, tBruno, bruno.getId());
	}

	private String bitacora(Escenario e, String token, String filtros) throws Exception {
		return mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/actividad?size=100" + filtros)
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
	}

	private static List<String> tipos(String pagina) {
		return JsonPath.read(pagina, "$.content[*].tipo");
	}

	@Test
	@SuppressWarnings("unchecked")
	void registraLoEsencialEnOrdenConSuDetalleYSinLaFirmaQueFallo() throws Exception {
		Escenario e = armarEscenario();
		String pagina = bitacora(e, e.ana(), "");

		assertThat(tipos(pagina)).containsExactly(
				"MIEMBRO_QUITADO", "MIEMBRO_ROL_CAMBIADO", "INVITACION_ACEPTADA", "INVITACION_ENVIADA",
				"HALLAZGO_BORRADO", "HALLAZGO_CREADO",
				"PREGUNTA_BORRADA", "PREGUNTA_ESCRITA", "PREGUNTA_APROBADA",
				"FASE_OBSERVADA", "FASE_PREPARADA",
				"PREGUNTA_EDITADA", "PREGUNTA_RECHAZADA", "PREGUNTA_ESCRITA", "FASE_INICIADA",
				"CICLO_RENOMBRADO", "CICLO_CREADO",
				"MIEMBRO_AGREGADO", "MIEMBRO_AGREGADO", "PROYECTO_CREADO");

		// El detalle, copiado en el momento: el ciclo con el nombre que tenía, el texto con su salto de línea.
		List<Map<String, Object>> entradas = JsonPath.read(pagina, "$.content");
		Map<String, Object> primeraPregunta = entradas.get(13);
		assertThat(primeraPregunta).containsEntry("usuarioNombre", "Ana Quispe").containsEntry("faseCodigo", "3.1")
				.containsEntry("grupo", "PREGUNTAS").containsEntry("reconstruida", false);
		assertThat((Map<String, Object>) primeraPregunta.get("detalle"))
				.containsEntry("texto", "¿Se concilian\nlas \"ventas\"?")
				.containsEntry("ciclo", "Ventas y cobranzas");
		assertThat((Map<String, Object>) entradas.get(12).get("detalle")).containsEntry("motivo", "Muy general");
		assertThat((Map<String, Object>) entradas.get(11).get("detalle")).containsEntry("volvioAPendiente", true);
		assertThat((Map<String, Object>) entradas.get(9).get("detalle"))
				.containsEntry("comentario", "Falta el ciclo de compras.\nY la nómina.");
		assertThat(entradas.get(9)).containsEntry("usuarioNombre", "Bruno Gerente");
		// Sin ciclo, la clave no viene.
		assertThat((Map<String, Object>) entradas.get(7).get("detalle")).doesNotContainKey("ciclo");
		assertThat((Map<String, Object>) entradas.get(15).get("detalle"))
				.containsEntry("de", "Ventas").containsEntry("a", "Ventas y cobranzas");
		// Del equipo, el nombre y el rol; nunca el correo.
		assertThat((Map<String, Object>) entradas.get(3).get("detalle"))
				.containsEntry("nombre", "Diego Junior").containsEntry("rol", "JUNIOR");
		assertThat(entradas.get(2)).containsEntry("usuarioNombre", "Diego Junior");
		assertThat((Map<String, Object>) entradas.get(1).get("detalle"))
				.containsEntry("de", "JUNIOR").containsEntry("a", "SENIOR");
		assertThat(pagina).doesNotContain("@ucb.edu.bo");
	}

	@Test
	void seFiltraPorGrupoSubFasePersonaYFechas() throws Exception {
		Escenario e = armarEscenario();
		assertThat(tipos(bitacora(e, e.ana(), "&grupo=PREGUNTAS"))).containsExactly(
				"PREGUNTA_BORRADA", "PREGUNTA_ESCRITA", "PREGUNTA_APROBADA",
				"PREGUNTA_EDITADA", "PREGUNTA_RECHAZADA", "PREGUNTA_ESCRITA");
		assertThat(tipos(bitacora(e, e.ana(), "&faseId=" + e.fase31())))
				.hasSize(9)
				.allMatch(t -> t.startsWith("PREGUNTA_") || t.startsWith("FASE_"));
		assertThat(tipos(bitacora(e, e.ana(), "&usuarioId=" + e.brunoId()))).containsExactly(
				"MIEMBRO_QUITADO", "MIEMBRO_ROL_CAMBIADO", "INVITACION_ENVIADA",
				"PREGUNTA_APROBADA", "FASE_OBSERVADA", "PREGUNTA_RECHAZADA", "MIEMBRO_AGREGADO");
		// En UTC («…Z»): un «+» en la URL se leería como espacio.
		String manana = OffsetDateTime.now(ZoneOffset.UTC).plusDays(1).withNano(0).toString();
		assertThat(tipos(bitacora(e, e.ana(), "&desde=" + manana))).isEmpty();
		assertThat(tipos(bitacora(e, e.ana(), "&hasta=" + manana))).hasSize(20);
		// Paginada, de lo más nuevo a lo más viejo.
		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/actividad?size=2&page=2")
						.header("Authorization", "Bearer " + e.ana()))
				.andExpect(jsonPath("$.content[0].tipo").value("HALLAZGO_BORRADO"))
				.andExpect(jsonPath("$.page.totalElements").value(20));
	}

	@Test
	void laVeElEquipoYElAdministradorPeroNoUnAjeno() throws Exception {
		Escenario e = armarEscenario();
		String ajeno = token(crearUsuario("Ajeno", RolSistema.USUARIO));
		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/actividad").header("Authorization", "Bearer " + ajeno))
				.andExpect(status().isForbidden());
		String admin = token(crearUsuario("Admin", RolSistema.ADMINISTRADOR));
		assertThat(tipos(bitacora(e, admin, ""))).hasSize(20);
		assertThat(tipos(bitacora(e, e.bruno(), ""))).hasSize(20);
	}

	// Las preguntas, solo en la del proyecto; el banco del administrador, en la del sistema (decisión del autor). Y un
	// texto con saltos de línea ya no rompe la del sistema (hasta el 2026-10-09, observar así era un 500).
	@Test
	void lasPreguntasNoVanALaBitacoraDelSistemaYElBancoSi() throws Exception {
		Escenario e = armarEscenario();
		String admin = token(crearUsuario("Admin", RolSistema.ADMINISTRADOR));
		String sistema = mockMvc.perform(get("/api/v1/auditoria?size=100&proyectoId=" + e.proyectoId())
						.header("Authorization", "Bearer " + admin))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		List<String> acciones = JsonPath.read(sistema, "$.content[*].accion");
		assertThat(acciones).contains("FASE_PREPARADA", "FASE_OBSERVADA").noneMatch(a -> a.startsWith("PREGUNTA"));
		List<String> detalles = JsonPath.read(sistema, "$.content[?(@.accion == 'FASE_OBSERVADA')].detalle");
		assertThat(detalles.getFirst()).contains("Falta el ciclo de compras.\\nY la nómina.");

		String categoria = "Bitácora " + UUID.randomUUID();
		Long enBanco = id(enviar("POST", "/api/v1/banco-preguntas", admin,
				"{\"categoria\":\"%s\",\"texto\":\"¿Se arquean\\nlos fondos?\"}".formatted(categoria))
				.andExpect(status().isCreated()));
		enviar("DELETE", "/api/v1/banco-preguntas/" + enBanco, admin, null).andExpect(status().isNoContent());
		String banco = mockMvc.perform(get("/api/v1/auditoria?size=5&accion=BANCO_PREGUNTA_BORRADA")
						.header("Authorization", "Bearer " + admin))
				.andReturn().getResponse().getContentAsString();
		List<String> borradas = JsonPath.read(banco, "$.content[*].detalle");
		assertThat(borradas.getFirst()).contains(categoria).contains("¿Se arquean\\nlos fondos?");
	}
}
