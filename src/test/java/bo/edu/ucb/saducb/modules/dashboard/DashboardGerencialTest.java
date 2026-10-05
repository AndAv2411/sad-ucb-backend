package bo.edu.ucb.saducb.modules.dashboard;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.modules.fase.entity.EstadoFase;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.entity.FaseHistorial;
import bo.edu.ucb.saducb.modules.fase.repository.FaseHistorialRepository;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/**
 * El panel gerencial del administrador (B3, 2026-10-05). La base de los tests la comparten todas las clases, así que
 * los conteos se comprueban sobre un período que solo usa esta clase (cada test arma el suyo, distinto).
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class DashboardGerencialTest {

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
	private FaseHistorialRepository faseHistorialRepository;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	private Usuario crearUsuario(RolSistema rol) {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Panel");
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
				.andReturn()
				.getResponse()
				.getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	private List<Fase> crearProyecto(String token, String periodo) throws Exception {
		String json = """
				{"nombre":"Panel %s","razonSocial":"Empresa","fechaInicio":"2026-11-01","fechaFin":"2027-06-30",\
				"horasPresupuestadas":100,"moneda":"BOB","periodo":"%s","rolCreador":"SENIOR","miembros":[]}"""
				.formatted(UUID.randomUUID(), periodo);
		String respuesta = mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(json))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long proyectoId = ((Number) JsonPath.read(respuesta, "$.id")).longValue();
		return faseRepository.findByProyectoIdOrderByOrden(proyectoId);
	}

	private static Fase fase(List<Fase> fases, String codigo) {
		return fases.stream().filter(f -> f.getCodigo().equals(codigo)).findFirst().orElseThrow();
	}

	@Test
	void cuentaProyectosSubFasesYObservacionesDelPeriodo() throws Exception {
		Usuario usuario = crearUsuario(RolSistema.USUARIO);
		String tokenUsuario = token(usuario);
		List<Fase> a = crearProyecto(tokenUsuario, "2031-1");
		List<Fase> b = crearProyecto(tokenUsuario, "2031-1");
		crearProyecto(tokenUsuario, "2031-2"); // otro período: no cuenta con el filtro

		Fase a11 = fase(a, "1.1");
		a11.setEstado(EstadoFase.APROBADO);
		faseRepository.save(a11);
		Fase b11 = fase(b, "1.1");
		b11.setEstado(EstadoFase.OBSERVADO);
		faseRepository.save(b11);
		// La 1.1 de B se observó dos veces, y la de A una: tres observaciones en dos proyectos.
		for (Fase f : List.of(b11, b11, a11)) {
			faseHistorialRepository.save(
					new FaseHistorial(f.getId(), EstadoFase.PREPARADO, EstadoFase.OBSERVADO, "Falta el sector", usuario.getId()));
		}

		String admin = token(crearUsuario(RolSistema.ADMINISTRADOR));
		mockMvc.perform(get("/api/v1/dashboard/gerencial").param("periodo", "2031-1").header("Authorization", "Bearer " + admin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.periodo").value("2031-1"))
				.andExpect(jsonPath("$.totalProyectos").value(2))
				.andExpect(jsonPath("$.proyectosPorPeriodo.length()").value(1))
				.andExpect(jsonPath("$.proyectosPorPeriodo[0].periodo").value("2031-1"))
				.andExpect(jsonPath("$.subFases.length()").value(12))
				.andExpect(jsonPath("$.subFases[0].codigo").value("1.1"))
				.andExpect(jsonPath("$.subFases[0].porEstado.APROBADO").value(1))
				.andExpect(jsonPath("$.subFases[0].porEstado.OBSERVADO").value(1))
				.andExpect(jsonPath("$.subFases[0].observaciones").value(3))
				.andExpect(jsonPath("$.subFases[0].proyectosObservados").value(2))
				.andExpect(jsonPath("$.subFases[1].porEstado.POR_INICIAR").value(2))
				.andExpect(jsonPath("$.subFases[1].observaciones").value(0))
				.andExpect(jsonPath("$.periodosDisponibles[?(@ == '2031-2')]").exists());
	}

	/**
	 * Desempeño por la nota, con la aprobación en 60 (decisión del autor, 2026-10-05), en los bordes de cada tramo. Solo
	 * agregados: la respuesta no trae ningún nombre ni identificador de estudiante.
	 */
	@Test
	void desempenoPorTramosDeNotaSinNombres() throws Exception {
		Usuario docente = crearUsuario(RolSistema.USUARIO);
		String tokenDocente = token(docente);
		Long proyectoId = crearProyecto(tokenDocente, "2033-1").get(0).getProyectoId();
		Long otroProyecto = crearProyecto(tokenDocente, "2033-2").get(0).getProyectoId();
		for (String nota : List.of("59.99", "60", "70", "70.01", "85", "100")) {
			Usuario estudiante = crearUsuario(RolSistema.USUARIO);
			jdbcTemplate.update(
					"INSERT INTO evaluacion (proyecto_id, usuario_id, evaluado_por, nota) VALUES (?, ?, ?, ?)",
					proyectoId, estudiante.getId(), docente.getId(), new java.math.BigDecimal(nota));
		}
		// En otro período y sin nota: ninguno de los dos cuenta con el filtro.
		jdbcTemplate.update(
				"INSERT INTO evaluacion (proyecto_id, usuario_id, evaluado_por, nota) VALUES (?, ?, ?, ?)",
				otroProyecto, crearUsuario(RolSistema.USUARIO).getId(), docente.getId(), new java.math.BigDecimal("10"));
		jdbcTemplate.update(
				"INSERT INTO evaluacion (proyecto_id, usuario_id, evaluado_por, nota) VALUES (?, ?, ?, NULL)",
				proyectoId, crearUsuario(RolSistema.USUARIO).getId(), docente.getId());

		String admin = token(crearUsuario(RolSistema.ADMINISTRADOR));
		String cuerpo = mockMvc.perform(get("/api/v1/dashboard/gerencial")
						.param("periodo", "2033-1")
						.header("Authorization", "Bearer " + admin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.desempeno.evaluaciones").value(6))
				.andExpect(jsonPath("$.desempeno.porTramo.REPROBADO").value(1))
				.andExpect(jsonPath("$.desempeno.porTramo.REGULAR").value(2))
				.andExpect(jsonPath("$.desempeno.porTramo.BUENO").value(2))
				.andExpect(jsonPath("$.desempeno.porTramo.EXCELENTE").value(1))
				.andExpect(jsonPath("$.desempeno.promedio").value(74.17))
				.andReturn()
				.getResponse()
				.getContentAsString();
		org.assertj.core.api.Assertions.assertThat(cuerpo).doesNotContain("usuarioId").doesNotContain("Usuario Panel");

		mockMvc.perform(get("/api/v1/dashboard/gerencial").param("periodo", "2031-2").header("Authorization", "Bearer " + admin))
				.andExpect(jsonPath("$.desempeno.porTramo.REPROBADO").isNumber());
	}

	@Test
	void sinFiltroCuentaTodosLosPeriodos() throws Exception {
		String tokenUsuario = token(crearUsuario(RolSistema.USUARIO));
		crearProyecto(tokenUsuario, "2032-1");
		String admin = token(crearUsuario(RolSistema.ADMINISTRADOR));
		mockMvc.perform(get("/api/v1/dashboard/gerencial").header("Authorization", "Bearer " + admin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.periodo").doesNotExist())
				.andExpect(jsonPath("$.proyectosPorPeriodo[?(@.periodo == '2032-1')]").exists())
				.andExpect(jsonPath("$.totalProyectos").isNumber());
	}

	@Test
	void unPeriodoMalEscritoDevuelve400() throws Exception {
		String admin = token(crearUsuario(RolSistema.ADMINISTRADOR));
		mockMvc.perform(get("/api/v1/dashboard/gerencial").param("periodo", "2031-3").header("Authorization", "Bearer " + admin))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.startsWith("periodo:")));
		mockMvc.perform(get("/api/v1/dashboard/gerencial")
						.param("periodo", "SIN_PERIODO")
						.header("Authorization", "Bearer " + admin))
				.andExpect(status().isOk());
	}

	@Test
	void soloElAdministrador() throws Exception {
		String usuario = token(crearUsuario(RolSistema.USUARIO));
		mockMvc.perform(get("/api/v1/dashboard/gerencial").header("Authorization", "Bearer " + usuario))
				.andExpect(status().isForbidden());
	}
}
