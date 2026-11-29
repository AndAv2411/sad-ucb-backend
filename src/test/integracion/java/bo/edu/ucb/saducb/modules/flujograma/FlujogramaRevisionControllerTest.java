package bo.edu.ucb.saducb.modules.flujograma;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * El flujograma de cada ciclo de la 3.2 (V63, pedido P8 de la presentación del 2026-10-13): los revisores lo aprueban o
 * lo rechazan con motivo, cambiar sus archivos lo vuelve pendiente, decidir sobre archivos viejos da 409, y las firmas
 * de la 3.2 se bloquean como las de la 3.1 con sus preguntas.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class FlujogramaRevisionControllerTest {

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

	/** Ana creó el proyecto (SENIOR) y sube; Bruno es GERENTE y revisa; Sofía es SOCIO. Ventas y Compras son ciclos. */
	private record Escenario(
			Long proyectoId, Map<String, Long> fases, Usuario anaUsuario, String ana, String bruno, String sofia,
			Long ventas, Long compras) {

		Long fase32() {
			return fases.get("3.2");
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

	private ResultActions como(String token, MockHttpServletRequestBuilder pedido, String cuerpo) throws Exception {
		pedido.header("Authorization", "Bearer " + token);
		if (cuerpo != null) {
			pedido.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
		}
		return mockMvc.perform(pedido);
	}

	private static Long id(ResultActions r) throws Exception {
		return ((Number) JsonPath.read(r.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
	}

	private void miembro(Long proyectoId, String token, Usuario usuario, String rol) throws Exception {
		como(token, post("/api/v1/proyectos/" + proyectoId + "/miembros"),
				"{\"usuarioId\":%d,\"rol\":\"%s\"}".formatted(usuario.getId(), rol)).andExpect(status().isCreated());
	}

	private Escenario armarEscenario() throws Exception {
		Usuario anaUsuario = crearUsuario("Ana Quispe", RolSistema.USUARIO);
		String ana = token(anaUsuario);
		Long proyectoId = id(como(ana, post("/api/v1/proyectos"), """
				{"nombre":"Auditoria %s","razonSocial":"Embotelladora del Sur S.A.","fechaInicio":"2026-11-01",\
				"fechaFin":"2027-06-30","horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-2","rolCreador":"SENIOR","miembros":[]}"""
				.formatted(UUID.randomUUID())).andExpect(status().isCreated()));
		Usuario bruno = crearUsuario("Bruno Gerente", RolSistema.USUARIO);
		Usuario sofia = crearUsuario("Sofía Socia", RolSistema.USUARIO);
		String tokenBruno = token(bruno);
		// Ana suma al gerente y el gerente a la socia: un rol de dirección lo da la dirección (ReglasDeMiembros).
		miembro(proyectoId, ana, bruno, "GERENTE");
		miembro(proyectoId, tokenBruno, sofia, "SOCIO");
		Map<String, Long> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId).stream()
				.collect(Collectors.toMap(Fase::getCodigo, Fase::getId));
		Long ventas = ciclo(proyectoId, ana, "Ventas");
		Long compras = ciclo(proyectoId, ana, "Compras");
		return new Escenario(proyectoId, fases, anaUsuario, ana, tokenBruno, token(sofia), ventas, compras);
	}

	private Long ciclo(Long proyectoId, String token, String nombre) throws Exception {
		return id(como(token, post("/api/v1/proyectos/" + proyectoId + "/ciclos"), "{\"nombre\":\"" + nombre + "\"}")
				.andExpect(status().isCreated()));
	}

	/** Un flujograma en la 3.2 (sin ciclo con {@code null}), subido por Ana. Devuelve su id. */
	private Long subir(Escenario e, Long cicloId, String nombre) throws Exception {
		var pedido = multipart("/api/v1/evidencias")
				.file(new MockMultipartFile("archivo", nombre, "application/pdf", ("diagrama " + nombre).getBytes()))
				.param("faseId", e.fase32().toString())
				.param("contexto", "FLUJOGRAMA")
				.header("Authorization", "Bearer " + e.ana());
		if (cicloId != null) {
			pedido.param("cicloId", cicloId.toString());
		}
		return id(mockMvc.perform(pedido).andExpect(status().isCreated()));
	}

	private Long nuevaVersion(Escenario e, Long evidenciaId) throws Exception {
		return id(mockMvc.perform(multipart("/api/v1/evidencias/" + evidenciaId + "/versiones")
						.file(new MockMultipartFile("archivo", "v2.pdf", "application/pdf", "otra versión".getBytes()))
						.header("Authorization", "Bearer " + e.ana()))
				.andExpect(status().isCreated()));
	}

	private ResultActions revisar(String token, Escenario e, Long cicloId, String accion, List<Long> ids, String motivo)
			throws Exception {
		String cuerpo = motivo == null
				? "{\"evidenciaIds\":%s}".formatted(ids)
				: "{\"evidenciaIds\":%s,\"motivo\":\"%s\"}".formatted(ids, motivo);
		return como(token, post("/api/v1/fases/" + e.fase32() + "/flujogramas/" + cicloId + "/" + accion), cuerpo);
	}

	private ResultActions firmar(Escenario e, String accion, String token) throws Exception {
		return como(token, post("/api/v1/fases/" + e.fase32() + "/" + accion), null);
	}

	private String listar(Escenario e) throws Exception {
		return como(e.ana(), get("/api/v1/fases/" + e.fase32() + "/flujogramas"), null)
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
	}

	private static String estadoDe(String lista, String ciclo) {
		List<String> estados = JsonPath.read(lista, "$[?(@.cicloNombre == '" + ciclo + "')].estado");
		return estados.isEmpty() ? null : estados.getFirst();
	}

	@Test
	void cadaCicloSeApruebaOSeRechazaYCambiarSusArchivosLoVuelvePendiente() throws Exception {
		Escenario e = armarEscenario();
		Long deVentas = subir(e, e.ventas(), "ventas.pdf");
		Long deCompras = subir(e, e.compras(), "compras.pdf");
		subir(e, null, "suelto.pdf");

		// Solo los ciclos con flujograma, por nombre, pendientes; el archivo sin ciclo no entra.
		String lista = listar(e);
		assertThat(JsonPath.<List<String>>read(lista, "$[*].cicloNombre")).containsExactly("Compras", "Ventas");
		assertThat(estadoDe(lista, "Ventas")).isEqualTo("PENDIENTE");

		// Rechazar exige motivo, y le avisa a quien subió el archivo.
		revisar(e.bruno(), e, e.compras(), "rechazar", List.of(deCompras), "  ").andExpect(status().isBadRequest());
		revisar(e.bruno(), e, e.compras(), "rechazar", List.of(deCompras), "No muestra quién autoriza el pago")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("RECHAZADO"))
				.andExpect(jsonPath("$.motivo").value("No muestra quién autoriza el pago"))
				.andExpect(jsonPath("$.revisadoPorNombre").value("Bruno Gerente"));
		assertThat(jdbcTemplate.queryForObject(
						"SELECT COUNT(*) FROM notificacion WHERE usuario_id = ? AND mensaje LIKE ?",
						Long.class, e.anaUsuario().getId(), "Bruno Gerente rechazó el flujograma de Compras (3.2): No muestra%"))
				.isEqualTo(1L);

		// Decidir mirando otros archivos que los vigentes: 409, y no se guarda nada.
		revisar(e.bruno(), e, e.ventas(), "aprobar", List.of(), null)
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Flujograma desactualizado"));
		revisar(e.bruno(), e, e.ventas(), "aprobar", List.of(deVentas), null)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estado").value("APROBADO"))
				.andExpect(jsonPath("$.motivo").value(nullValue()));

		// Una versión nueva (lo mismo que guardar desde el editor) lo vuelve pendiente, sin la revisión de antes.
		Long ventasV2 = nuevaVersion(e, deVentas);
		lista = listar(e);
		assertThat(estadoDe(lista, "Ventas")).isEqualTo("PENDIENTE");
		assertThat(JsonPath.<List<Object>>read(lista, "$[?(@.cicloNombre == 'Ventas')].revisadoPor")).containsOnlyNulls();
		revisar(e.bruno(), e, e.ventas(), "aprobar", List.of(deVentas), null).andExpect(status().isConflict());
		revisar(e.bruno(), e, e.ventas(), "aprobar", List.of(ventasV2), null).andExpect(status().isOk());

		// Otro archivo en el ciclo, igual; y uno rechazado se aprueba directamente.
		Long otroDeCompras = subir(e, e.compras(), "compras-2.pdf");
		assertThat(estadoDe(listar(e), "Compras")).isEqualTo("PENDIENTE");
		revisar(e.bruno(), e, e.compras(), "aprobar", List.of(otroDeCompras, deCompras), null)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.evidenciaIds.length()").value(2));

		// Borrar uno también: lo aprobado ya no es lo que hay.
		como(e.ana(), delete("/api/v1/evidencias/" + otroDeCompras), null)
				.andExpect(status().isNoContent());
		assertThat(estadoDe(listar(e), "Compras")).isEqualTo("PENDIENTE");

		assertThat(jdbcTemplate.queryForList(
						"SELECT tipo FROM actividad_proyecto WHERE proyecto_id = ? AND tipo LIKE 'FLUJOGRAMA%' ORDER BY id",
						String.class, e.proyectoId()))
				.containsExactly("FLUJOGRAMA_RECHAZADO", "FLUJOGRAMA_APROBADO", "FLUJOGRAMA_APROBADO", "FLUJOGRAMA_APROBADO");
	}

	/** Como las preguntas de la 3.1: rechazados no dejan preparar; pendientes o rechazados, no revisar ni aprobar. */
	@Test
	void lasFirmasDeLa32EsperanLosFlujogramasDeCadaCiclo() throws Exception {
		Escenario e = armarEscenario();
		Long deVentas = subir(e, e.ventas(), "ventas.pdf");
		Long deCompras = subir(e, e.compras(), "compras.pdf");
		revisar(e.bruno(), e, e.compras(), "rechazar", List.of(deCompras), "Incompleto").andExpect(status().isOk());

		firmar(e, "preparar", e.ana())
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Firma bloqueada"))
				.andExpect(jsonPath("$.detail").value("No se puede marcar como preparada la sub-fase: queda 1 flujograma "
						+ "rechazado (Compras). Corrígelo antes de entregarla a revisión."));

		revisar(e.bruno(), e, e.compras(), "aprobar", List.of(deCompras), null).andExpect(status().isOk());
		firmar(e, "preparar", e.ana()).andExpect(status().isOk());
		// Rechazar con la sub-fase preparada no la hace retroceder: sigue preparada, con «Revisado» bloqueado.
		revisar(e.bruno(), e, e.compras(), "rechazar", List.of(deCompras), "Mejor no").andExpect(status().isOk());
		firmar(e, "revisar", e.bruno())
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.detail").value("No se puede marcar como revisada la sub-fase: quedan 1 flujograma "
						+ "pendiente de revisión (Ventas) y 1 flujograma rechazado (Compras)."));

		revisar(e.bruno(), e, e.compras(), "aprobar", List.of(deCompras), null).andExpect(status().isOk());
		revisar(e.bruno(), e, e.ventas(), "aprobar", List.of(deVentas), null).andExpect(status().isOk());
		firmar(e, "revisar", e.bruno()).andExpect(status().isOk());
		// Revisada, ya no se revisa ningún ciclo; y se aprueba.
		revisar(e.bruno(), e, e.ventas(), "rechazar", List.of(deVentas), "Tarde").andExpect(status().isConflict());
		firmar(e, "aprobar", e.sofia()).andExpect(status().isOk());
	}

	/** Sin flujogramas en ningún ciclo (los sin ciclo no cuentan), la 3.2 se firma como antes. */
	@Test
	void sinFlujogramasEnCiclosLa32SeFirmaComoAntes() throws Exception {
		Escenario e = armarEscenario();
		subir(e, null, "suelto.pdf");
		assertThat(JsonPath.<List<Object>>read(listar(e), "$")).isEmpty();
		firmar(e, "preparar", e.ana()).andExpect(status().isOk());
		firmar(e, "revisar", e.bruno()).andExpect(status().isOk());
		firmar(e, "aprobar", e.sofia()).andExpect(status().isOk());
	}

	private ResultActions entendimiento(String token, Escenario e, Long cicloId, String cuerpo) throws Exception {
		return como(token, put("/api/v1/fases/" + e.fase32() + "/flujogramas/" + cicloId + "/entendimiento"), cuerpo);
	}

	/**
	 * V70: la narrativa del proceso y la prueba de recorrido de cada ciclo. Se guardan en el ciclo, con versión;
	 * cambiarlas devuelve a pendiente la revisión del flujograma; revisar con otra versión a la vista, 409; y con la
	 * 3.2 revisada ya no se editan.
	 */
	@Test
	void elEntendimientoDelCicloSeGuardaYCambiarloDevuelveElFlujogramaAPendiente() throws Exception {
		Escenario e = armarEscenario();
		Long deVentas = subir(e, e.ventas(), "ventas.pdf");

		String guardado = entendimiento(e.ana(), e, e.ventas(), """
				{"narrativaProceso":"  El vendedor emite la factura y caja cobra  ","pruebaRecorrido":"Factura 1520 de marzo"}""")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.narrativaProceso").value("El vendedor emite la factura y caja cobra"))
				.andExpect(jsonPath("$.entendimientoVersion").isNotEmpty())
				.andReturn().getResponse().getContentAsString();
		String version = JsonPath.read(guardado, "$.entendimientoVersion");
		// Se relee con el ciclo, que es donde lo toma la pantalla.
		como(e.ana(), get("/api/v1/proyectos/" + e.proyectoId() + "/ciclos"), null)
				.andExpect(jsonPath("$[?(@.nombre == 'Ventas')].pruebaRecorrido").value("Factura 1520 de marzo"));

		// Aprobado con ese entendimiento a la vista; con otra versión a la vista, 409.
		como(e.bruno(), post("/api/v1/fases/" + e.fase32() + "/flujogramas/" + e.ventas() + "/aprobar"),
				"{\"evidenciaIds\":[%d],\"entendimientoVersion\":\"2026-01-01T00:00:00Z\"}".formatted(deVentas))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Flujograma desactualizado"));
		como(e.bruno(), post("/api/v1/fases/" + e.fase32() + "/flujogramas/" + e.ventas() + "/aprobar"),
				"{\"evidenciaIds\":[%d],\"entendimientoVersion\":\"%s\"}".formatted(deVentas, version))
				.andExpect(status().isOk());

		// Guardar lo mismo no toca la aprobación; cambiarlo, sí. Con una versión vieja, 409 y nada cambia.
		entendimiento(e.ana(), e, e.ventas(), """
				{"narrativaProceso":"El vendedor emite la factura y caja cobra","pruebaRecorrido":"Factura 1520 de marzo",\
				"version":"%s"}""".formatted(version)).andExpect(status().isOk());
		assertThat(estadoDe(listar(e), "Ventas")).isEqualTo("APROBADO");
		entendimiento(e.ana(), e, e.ventas(), """
				{"narrativaProceso":"Otra cosa","version":"2026-01-01T00:00:00Z"}""").andExpect(status().isConflict());
		entendimiento(e.ana(), e, e.ventas(), """
				{"narrativaProceso":"El vendedor factura, caja cobra y contabilidad registra",\
				"pruebaRecorrido":"Factura 1520 de marzo","version":"%s"}""".formatted(version)).andExpect(status().isOk());
		assertThat(estadoDe(listar(e), "Ventas")).isEqualTo("PENDIENTE");

		// Un ciclo sin flujograma también lo tiene; uno de otro proyecto, 404; y el administrador no escribe.
		entendimiento(e.ana(), e, e.compras(), "{\"narrativaProceso\":\"El jefe aprueba la orden de compra\"}")
				.andExpect(status().isOk());
		Escenario otro = armarEscenario();
		entendimiento(e.ana(), e, otro.ventas(), "{\"narrativaProceso\":\"x\"}").andExpect(status().isNotFound());
		String admin = token(crearUsuario("Admin", RolSistema.ADMINISTRADOR));
		entendimiento(admin, e, e.ventas(), "{\"narrativaProceso\":\"x\"}").andExpect(status().isForbidden());

		// Con la 3.2 revisada, el contenido queda bloqueado.
		Long vigente = JsonPath.<List<Integer>>read(listar(e), "$[?(@.cicloNombre == 'Ventas')].evidenciaIds[0]")
				.getFirst().longValue();
		revisar(e.bruno(), e, e.ventas(), "aprobar", List.of(vigente), null).andExpect(status().isOk());
		firmar(e, "preparar", e.ana()).andExpect(status().isOk());
		firmar(e, "revisar", e.bruno()).andExpect(status().isOk());
		entendimiento(e.ana(), e, e.ventas(), "{\"narrativaProceso\":\"Tarde\"}").andExpect(status().isConflict());
	}

	@Test
	void quienRevisaYDonde() throws Exception {
		Escenario e = armarEscenario();
		Long deVentas = subir(e, e.ventas(), "ventas.pdf");
		// La senior sube pero no revisa; el administrador sin ser del equipo mira pero no revisa.
		revisar(e.ana(), e, e.ventas(), "aprobar", List.of(deVentas), null).andExpect(status().isForbidden());
		String admin = token(crearUsuario("Admin", RolSistema.ADMINISTRADOR));
		revisar(admin, e, e.ventas(), "aprobar", List.of(deVentas), null).andExpect(status().isForbidden());
		como(admin, get("/api/v1/fases/" + e.fase32() + "/flujogramas"), null).andExpect(status().isOk());
		// Quien no es del proyecto, ni eso.
		Escenario otro = armarEscenario();
		como(otro.ana(), get("/api/v1/fases/" + e.fase32() + "/flujogramas"), null).andExpect(status().isForbidden());

		// Fuera de la 3.2, 400; un ciclo de otro proyecto, 404; un ciclo sin flujogramas, 400.
		como(e.bruno(), get("/api/v1/fases/" + e.fases().get("3.1") + "/flujogramas"), null)
				.andExpect(status().isBadRequest());
		revisar(e.bruno(), e, otro.ventas(), "aprobar", List.of(deVentas), null).andExpect(status().isNotFound());
		revisar(e.bruno(), e, e.compras(), "aprobar", List.of(), null)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value("cicloId: el ciclo no tiene flujogramas en la 3.2"));
	}
}
