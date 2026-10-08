package bo.edu.ucb.saducb.modules.programa;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import java.util.List;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.hamcrest.Matchers;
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
 * El programa de auditoría de 5.3, Planificación detallada (Figura 35; era la 5.1 hasta V36): un CRUD de procedimientos, con los vínculos a 4.3, a los ciclos y a
 * los miembros <b>restringidos al mismo proyecto</b>, y la justificación obligatoria al aceptar una sugerencia de IA.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ProcedimientoControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private FaseRepository faseRepository;

	private record Escenario(String token, Long usuarioId, Long proyectoId, Map<String, Long> fases) {

		Long fase(String codigo) {
			return fases.get(codigo);
		}
	}

	// El mockup: el procedimiento con su riesgo, ciclo, aserción, responsable y referencia al papel de trabajo, y la
	// respuesta con los nombres ya resueltos para dibujar la fila.
	@Test
	void crearDevuelveLosVinculosConSusNombres() throws Exception {
		Escenario e = armar();
		Long riesgoId = crearRiesgo(e, "Ventas registradas sin documento de respaldo");
		Long cicloId = crearCiclo(e, "Ventas y cuentas por cobrar");

		crear(e, """
				{"procedimiento":"  Confirmación externa de saldos a la fecha de corte  ","riesgoId":%d,"cicloId":%d,\
				"aserciones":["VALORACION","EXISTENCIA","EXISTENCIA"],"responsable":" Luis Quispe · Auditor junior ","referenciaPapelTrabajo":"C-1",\
				"referenciaNia":"NIA 505"}"""
				.formatted(riesgoId, cicloId))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.procedimiento").value("Confirmación externa de saldos a la fecha de corte"))
				.andExpect(jsonPath("$.riesgoDescripcion").value("Ventas registradas sin documento de respaldo"))
				.andExpect(jsonPath("$.cicloNombre").value("Ventas y cuentas por cobrar"))
				.andExpect(jsonPath("$.responsable").value("Luis Quispe · Auditor junior"))
				// Varias aserciones (V35): en el orden del enum y sin repetir.
				.andExpect(jsonPath("$.aserciones.length()").value(2))
				.andExpect(jsonPath("$.aserciones[0]").value("EXISTENCIA"))
				.andExpect(jsonPath("$.aserciones[1]").value("VALORACION"))
				.andExpect(jsonPath("$.referenciaPapelTrabajo").value("C-1"))
				.andExpect(jsonPath("$.sugeridoPorIa").value(false));

		mockMvc.perform(get("/api/v1/fases/" + e.fase("5.3") + "/procedimientos").header("Authorization", bearer(e)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1));
	}

	// Un procedimiento general, sin riesgo, también es válido: lo obligatorio es el texto y el ciclo o la cuenta.
	@Test
	void obligatoriosElProcedimientoYElCicloOLaCuenta() throws Exception {
		Escenario e = armar();
		crear(e, "{\"cuenta\":\"Caja y bancos\",\"procedimiento\":\"Revisión analítica general\"}").andExpect(status().isCreated());
		crear(e, "{\"cuenta\":\"Caja y bancos\",\"procedimiento\":\"   \"}").andExpect(status().isBadRequest());
	}

	// B7 del Dr. Mendoza (V52): cada procedimiento va en un ciclo o en una cuenta, exactamente uno de los dos.
	@Test
	void vaEnUnCicloOEnUnaCuentaNoEnLosDosNiEnNinguno() throws Exception {
		Escenario e = armar();
		Long cicloId = crearCiclo(e, "Compras y cuentas por pagar");

		crear(e, "{\"procedimiento\":\"Sin ciclo ni cuenta\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value("cicloId: elige el ciclo o escribe la cuenta del procedimiento"));
		// Una cuenta en blanco es como no tenerla.
		crear(e, "{\"procedimiento\":\"Cuenta en blanco\",\"cuenta\":\"   \"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(Matchers.startsWith("cicloId:")));
		crear(e, "{\"procedimiento\":\"Los dos\",\"cicloId\":%d,\"cuenta\":\"Proveedores\"}".formatted(cicloId))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value("cuenta: va en un ciclo o en una cuenta, no en los dos"));
		crear(e, "{\"procedimiento\":\"Muy larga\",\"cuenta\":\"%s\"}".formatted("x".repeat(201)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(Matchers.startsWith("cuenta:")));

		// La cuenta se guarda sin espacios de más; el ciclo, en null.
		String cuerpo = crear(e, "{\"procedimiento\":\"Circularizar proveedores\",\"cuenta\":\"  Cuentas   por pagar \"}")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.cuenta").value("Cuentas por pagar"))
				.andExpect(jsonPath("$.cicloId").value(Matchers.nullValue()))
				.andReturn().getResponse().getContentAsString();
		Long id = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
		String version = JsonPath.read(cuerpo, "$.version");

		// Al editar vale lo mismo: pasar de la cuenta al ciclo deja la cuenta vacía.
		editar(e, id, "{\"procedimiento\":\"Circularizar proveedores\",\"version\":\"%s\"}".formatted(version))
				.andExpect(status().isBadRequest());
		editar(e, id, "{\"procedimiento\":\"Circularizar proveedores\",\"cicloId\":%d,\"version\":\"%s\"}".formatted(cicloId, version))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.cicloNombre").value("Compras y cuentas por pagar"))
				.andExpect(jsonPath("$.cuenta").value(Matchers.nullValue()));
	}

	// Borrar el ciclo deja sus procedimientos sin ninguno de los dos (ON DELETE SET NULL): no da error, y para volver
	// a guardarlos hay que asignarles uno.
	@Test
	void borrarElCicloDejaElProcedimientoSinCicloNiCuenta() throws Exception {
		Escenario e = armar();
		Long cicloId = crearCiclo(e, "Tesorería");
		String cuerpo = crear(e, "{\"procedimiento\":\"Arqueo de caja\",\"cicloId\":%d}".formatted(cicloId))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		Long id = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
		mockMvc.perform(delete("/api/v1/ciclos/" + cicloId).header("Authorization", bearer(e)))
				.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/v1/fases/" + e.fase("5.3") + "/procedimientos").header("Authorization", bearer(e)))
				.andExpect(jsonPath("$[0].id").value(id))
				.andExpect(jsonPath("$[0].cicloId").value(Matchers.nullValue()))
				.andExpect(jsonPath("$[0].cuenta").value(Matchers.nullValue()));
	}

	// Sin esto, adivinar un id permitiría colgar un procedimiento de un riesgo ajeno y leer su descripción.
	@Test
	void losVinculosTienenQueSerDelMismoProyecto() throws Exception {
		Escenario e = armar();
		Escenario otro = armar();
		Long riesgoAjeno = crearRiesgo(otro, "Riesgo de otro proyecto");
		Long cicloAjeno = crearCiclo(otro, "Ciclo ajeno");

		crear(e, "{\"cuenta\":\"Caja y bancos\",\"procedimiento\":\"x x x\",\"riesgoId\":%d}".formatted(riesgoAjeno))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(Matchers.startsWith("riesgoId:")));
		crear(e, "{\"procedimiento\":\"x x x\",\"cicloId\":%d}".formatted(cicloAjeno))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(Matchers.startsWith("cicloId:")));
	}

	// El responsable es texto desde V34: normalmente alguien del equipo de 2.1, que puede no tener cuenta en el
	// sistema. No se valida contra los miembros; solo el largo de la columna.
	@Test
	void elResponsableEsTextoLibreConTope() throws Exception {
		Escenario e = armar();
		crear(e, "{\"cuenta\":\"Caja y bancos\",\"procedimiento\":\"Arqueo de caja\",\"responsable\":\"Ana Pérez · Auditora externa\"}")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.responsable").value("Ana Pérez · Auditora externa"));
		crear(e, "{\"cuenta\":\"Caja y bancos\",\"procedimiento\":\"Arqueo de caja\",\"responsable\":\"   \"}")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.responsable").value(Matchers.nullValue()));
		crear(e, "{\"cuenta\":\"Caja y bancos\",\"procedimiento\":\"Arqueo de caja\",\"responsable\":\"%s\"}".formatted("x".repeat(261)))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(Matchers.startsWith("responsable:")));
	}

	// Desde V36 (2026-09-30) el programa es la 5.3, Planificación detallada: la 5.1 es ahora «Asuntos clave de
	// auditoría» y tampoco lo tiene.
	@Test
	void soloExisteEnLaSubFase53() throws Exception {
		Escenario e = armar();
		for (String otra : List.of("4.3", "5.1")) {
			mockMvc.perform(post("/api/v1/fases/" + e.fase(otra) + "/procedimientos")
							.header("Authorization", bearer(e))
							.contentType(MediaType.APPLICATION_JSON)
							.content("{\"cuenta\":\"Caja y bancos\",\"procedimiento\":\"Algo\"}"))
					.andExpect(status().isBadRequest());
			mockMvc.perform(get("/api/v1/fases/" + e.fase(otra) + "/procedimientos").header("Authorization", bearer(e)))
					.andExpect(status().isBadRequest());
		}
	}

	// Aceptar una sugerencia de la IA exige justificarla; la marca y la justificación quedan al editar.
	@Test
	void aceptarUnaSugerenciaExigeJustificacionYLaMarcaQueda() throws Exception {
		Escenario e = armar();
		crear(e, "{\"cuenta\":\"Caja y bancos\",\"procedimiento\":\"Prueba de corte\",\"sugeridoPorIa\":true}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(Matchers.startsWith("justificacionAceptacion:")));

		String cuerpo = crear(e, """
				{"cuenta":"Caja y bancos","procedimiento":"Prueba de corte","sugeridoPorIa":true,\
				"justificacionAceptacion":"El corte no tiene procedimiento formal según 3.1."}""")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.sugeridoPorIa").value(true))
				.andReturn().getResponse().getContentAsString();
		Long id = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();

		mockMvc.perform(put("/api/v1/procedimientos/" + id)
						.header("Authorization", bearer(e))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"cuenta\":\"Caja y bancos\",\"procedimiento\":\"Prueba de corte de los últimos cinco días\",\"sugeridoPorIa\":false}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.sugeridoPorIa").value(true))
				.andExpect(jsonPath("$.justificacionAceptacion").value("El corte no tiene procedimiento formal según 3.1."));
	}

	// V54: como en los riesgos, «sin respaldo normativo» se fija al crear uno sugerido y no cambia al editar.
	@Test
	void sinRespaldoNormativoSeFijaAlCrearUnoSugerido() throws Exception {
		Escenario e = armar();
		String cuerpo = crear(e, """
				{"cuenta":"Caja y bancos","procedimiento":"Arqueo","sugeridoPorIa":true,\
				"justificacionAceptacion":"Responde al riesgo de caja.","sinRespaldoNormativo":true}""")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.sinRespaldoNormativo").value(true))
				.andReturn().getResponse().getContentAsString();
		Long id = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
		editar(e, id, "{\"cuenta\":\"Caja y bancos\",\"procedimiento\":\"Arqueo sorpresivo\",\"sinRespaldoNormativo\":false}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.sinRespaldoNormativo").value(true));
		crear(e, "{\"cuenta\":\"Caja y bancos\",\"procedimiento\":\"Propio\",\"sinRespaldoNormativo\":true}")
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.sinRespaldoNormativo").value(false));
	}

	// Bloqueo optimista, como en la matriz de riesgos.
	@Test
	void editarConVersionViejaDa409YNoEscribe() throws Exception {
		Escenario e = armar();
		String cuerpo = crear(e, "{\"cuenta\":\"Caja y bancos\",\"procedimiento\":\"Original\"}").andReturn().getResponse().getContentAsString();
		Long id = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
		String version = JsonPath.read(cuerpo, "$.version");

		editar(e, id, "{\"cuenta\":\"Caja y bancos\",\"procedimiento\":\"Primera edición\",\"version\":\"%s\"}".formatted(version))
				.andExpect(status().isOk());
		editar(e, id, "{\"cuenta\":\"Caja y bancos\",\"procedimiento\":\"Pisaría la primera\",\"version\":\"%s\"}".formatted(version))
				.andExpect(status().isConflict());
		mockMvc.perform(get("/api/v1/fases/" + e.fase("5.3") + "/procedimientos").header("Authorization", bearer(e)))
				.andExpect(jsonPath("$[0].procedimiento").value("Primera edición"));
	}

	// Borrar el riesgo no borra el procedimiento: queda sin vínculo (ON DELETE SET NULL) para reasignarlo.
	@Test
	void borrarElRiesgoDejaElProcedimientoSinVinculo() throws Exception {
		Escenario e = armar();
		Long riesgoId = crearRiesgo(e, "Riesgo que se va a borrar");
		crear(e, "{\"cuenta\":\"Caja y bancos\",\"procedimiento\":\"Sigue en el programa\",\"riesgoId\":%d}".formatted(riesgoId))
				.andExpect(status().isCreated());
		mockMvc.perform(delete("/api/v1/riesgos/" + riesgoId).header("Authorization", bearer(e)))
				.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/v1/fases/" + e.fase("5.3") + "/procedimientos").header("Authorization", bearer(e)))
				.andExpect(jsonPath("$[0].procedimiento").value("Sigue en el programa"))
				.andExpect(jsonPath("$[0].riesgoId").value(Matchers.nullValue()));
	}

	@Test
	void borrar() throws Exception {
		Escenario e = armar();
		String cuerpo = crear(e, "{\"cuenta\":\"Caja y bancos\",\"procedimiento\":\"Se va\"}").andReturn().getResponse().getContentAsString();
		Long id = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
		mockMvc.perform(delete("/api/v1/procedimientos/" + id).header("Authorization", bearer(e)))
				.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/v1/fases/" + e.fase("5.3") + "/procedimientos").header("Authorization", bearer(e)))
				.andExpect(jsonPath("$.length()").value(0));
	}

	@Test
	void noMiembroRecibe403EnTodo() throws Exception {
		Escenario e = armar();
		String cuerpo = crear(e, "{\"cuenta\":\"Caja y bancos\",\"procedimiento\":\"Propio\"}").andReturn().getResponse().getContentAsString();
		Long id = ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
		String ajeno = "Bearer " + token(crearUsuario().getEmail());

		mockMvc.perform(get("/api/v1/fases/" + e.fase("5.3") + "/procedimientos").header("Authorization", ajeno))
				.andExpect(status().isForbidden());
		mockMvc.perform(put("/api/v1/procedimientos/" + id)
						.header("Authorization", ajeno)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"cuenta\":\"Caja y bancos\",\"procedimiento\":\"Ajeno\"}"))
				.andExpect(status().isForbidden());
		mockMvc.perform(delete("/api/v1/procedimientos/" + id).header("Authorization", ajeno))
				.andExpect(status().isForbidden());
		// Uno que no existe responde igual que uno ajeno: no se revela qué ids existen.
		mockMvc.perform(delete("/api/v1/procedimientos/999999999").header("Authorization", bearer(e)))
				.andExpect(status().isForbidden());
	}

	// ------------------------------------------------------------------------------------------------------------

	private ResultActions crear(Escenario e, String json) throws Exception {
		return mockMvc.perform(post("/api/v1/fases/" + e.fase("5.3") + "/procedimientos")
				.header("Authorization", bearer(e))
				.contentType(MediaType.APPLICATION_JSON)
				.content(json));
	}

	private ResultActions editar(Escenario e, Long id, String json) throws Exception {
		return mockMvc.perform(put("/api/v1/procedimientos/" + id)
				.header("Authorization", bearer(e))
				.contentType(MediaType.APPLICATION_JSON)
				.content(json));
	}

	private Long crearRiesgo(Escenario e, String descripcion) throws Exception {
		String cuerpo = mockMvc.perform(post("/api/v1/fases/" + e.fase("4.3") + "/riesgos")
						.header("Authorization", bearer(e))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"descripcion\":\"" + descripcion + "\",\"impacto\":4,\"probabilidad\":3}"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
	}

	private Long crearCiclo(Escenario e, String nombre) throws Exception {
		String cuerpo = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/ciclos")
						.header("Authorization", bearer(e))
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"" + nombre + "\"}"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
	}

	private static String bearer(Escenario e) {
		return "Bearer " + e.token();
	}

	private Escenario armar() throws Exception {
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
				.andReturn().getResponse().getContentAsString();
		Long proyectoId = ((Number) JsonPath.read(response, "$.id")).longValue();
		Map<String, Long> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId).stream()
				.collect(Collectors.toMap(Fase::getCodigo, Fase::getId));
		return new Escenario(token, usuario.getId(), proyectoId, fases);
	}

	private Usuario crearUsuario() {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Programa");
		usuario.setEmail("test-" + UUID.randomUUID() + "@ucb.edu.bo");
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(RolSistema.USUARIO);
		usuario.setActivo(true);
		return usuarioRepository.save(usuario);
	}

	private String token(String email) throws Exception {
		String body = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}
}
