package bo.edu.ucb.saducb.modules.proyecto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.common.audit.AuditoriaLog;
import bo.edu.ucb.saducb.common.audit.AuditoriaLogRepository;
import bo.edu.ucb.saducb.common.exception.BalanceMinimoRolException;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.proyecto.entity.EstadoProyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.Moneda;
import bo.edu.ucb.saducb.modules.proyecto.entity.Proyecto;
import bo.edu.ucb.saducb.modules.proyecto.entity.RolProyecto;
import bo.edu.ucb.saducb.modules.proyecto.repository.ProyectoRepository;
import bo.edu.ucb.saducb.modules.proyecto.service.ProyectoService;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class ProyectoControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private ProyectoRepository proyectoRepository;

	@Autowired
	private FaseRepository faseRepository;

	@Autowired
	private AuditoriaLogRepository auditoriaLogRepository;

	@Autowired
	private ProyectoService proyectoService;

	private Usuario crearUsuario(RolSistema rolSistema) {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario " + rolSistema);
		usuario.setEmail("test-" + UUID.randomUUID() + "@ucb.edu.bo");
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(rolSistema);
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

	private Long crearProyecto(String token, String rolCreador, String miembrosJson) throws Exception {
		String body = """
				{"nombre":"Auditoria %s","razonSocial":"Empresa de Prueba S.A.","fechaInicio":"2026-01-01",\
				"fechaFin":"2026-06-30","horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-1","rolCreador":"%s","miembros":%s}"""
				.formatted(UUID.randomUUID(), rolCreador, miembrosJson);
		String response = mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return ((Number) JsonPath.read(response, "$.id")).longValue();
	}

	/**
	 * El detalle trae {@code creadoEn} (2026-09-24), que hasta ahora existía en la tabla pero no salía por la API.
	 *
	 * <p>Lo que fija el test no es el valor —es la hora de correrlo— sino que <b>viaje y sea un instante con
	 * zona</b>, no un {@code LocalDate} como {@code fechaInicio}. El cliente los formatea distinto: uno se
	 * convierte a la zona local y el otro no, y confundirlos corre la fecha un día.
	 */
	@Test
	void elDetalleDelProyectoTraeCuandoSeCreo() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		OffsetDateTime antes = OffsetDateTime.now().minusMinutes(1);

		Long proyectoId = crearProyecto(token, "SENIOR", "[]");

		String json = mockMvc.perform(get("/api/v1/proyectos/" + proyectoId).header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.creadoEn").exists())
				.andReturn()
				.getResponse()
				.getContentAsString();

		// Con offset, y de ahora: si saliera como fecha de calendario esto no parsearía.
		OffsetDateTime creadoEn = OffsetDateTime.parse(JsonPath.read(json, "$.creadoEn"));
		assertThat(creadoEn).isAfter(antes).isBeforeOrEqualTo(OffsetDateTime.now().plusMinutes(1));
	}

	// Crear un proyecto siembra automáticamente las 11 sub-fases (5 grupos padre) y agrega al creador como miembro con el rol elegido.
	@Test
	void crearProyectoSiembraFasesYAgregaCreadorComoMiembro() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());

		Long proyectoId = crearProyecto(token, "SENIOR", "[]");

		mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/fases").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(5))
				.andExpect(jsonPath("$[0].fases.length()").value(2))
				.andExpect(jsonPath("$[4].fases.length()").value(3)) // 5.1, 5.2 y 5.3 desde V36
				.andExpect(jsonPath("$[0].fases[0].estado").doesNotExist());

		mockMvc.perform(
						get("/api/v1/proyectos/" + proyectoId + "/miembros").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].usuarioId").value(creador.getId()))
				.andExpect(jsonPath("$[0].rol").value("SENIOR"));
	}

	// Un usuario que no es miembro del proyecto recibe 403 tanto en GET como en PUT — no alcanza con estar logueado.
	@Test
	void noMiembroRecibe403EnGetYPut() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		Long proyectoId = crearProyecto(token(creador.getEmail()), "GERENTE", "[]");

		Usuario ajeno = crearUsuario(RolSistema.USUARIO);
		String tokenAjeno = token(ajeno.getEmail());

		mockMvc.perform(get("/api/v1/proyectos/" + proyectoId).header("Authorization", "Bearer " + tokenAjeno))
				.andExpect(status().isForbidden());

		String updateJson = """
				{"nombre":"x","razonSocial":"y","fechaInicio":"2026-01-01","fechaFin":"2026-06-30",\
				"horasPresupuestadas":100,"moneda":"BOB"}""";
		mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
						.header("Authorization", "Bearer " + tokenAjeno)
						.contentType(MediaType.APPLICATION_JSON)
						.content(updateJson))
				.andExpect(status().isForbidden());
	}

	// Editar el proyecto y agregar miembros no requiere ser revisor — cualquier miembro (incluido un operativo) puede hacerlo.
	// Mientras el proyecto no tenga dirección, también con un rol de dirección: si no, un proyecto creado por un JUNIOR
	// solo nunca podría sumar a su gerente o socio (revisión del 2026-11-29).
	@Test
	void miembroOperativoPuedeEditarProyectoYAgregarMiembros() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "JUNIOR", "[]");

		String updateJson = """
				{"nombre":"Nombre editado","razonSocial":"Razon editada","fechaInicio":"2026-01-01",\
				"fechaFin":"2026-06-30","horasPresupuestadas":800,"moneda":"USD"}""";
		mockMvc.perform(put("/api/v1/proyectos/" + proyectoId)
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(updateJson))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nombre").value("Nombre editado"));

		Usuario nuevoMiembro = crearUsuario(RolSistema.USUARIO);
		String agregarJson = """
				{"usuarioId":%d,"rol":"SUPERVISOR"}""".formatted(nuevoMiembro.getId());
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(agregarJson))
				.andExpect(status().isCreated());
	}

	// ADMINISTRADOR puede ver cualquier proyecto sin ser miembro — bypass total de la membresía por rol de sistema.
	@Test
	void administradorAccedeSinSerMiembro() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		Long proyectoId = crearProyecto(token(creador.getEmail()), "GERENTE", "[]");

		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		mockMvc.perform(get("/api/v1/proyectos/" + proyectoId).header("Authorization", "Bearer " + token(admin.getEmail())))
				.andExpect(status().isOk());
	}

	// GET /proyectos solo lista los proyectos donde el usuario es miembro; ADMINISTRADOR ve los de todos.
	@Test
	void listarProyectosFiltraPorMembresiaYAdministradorVeTodos() throws Exception {
		Usuario userA = crearUsuario(RolSistema.USUARIO);
		String tokenA = token(userA.getEmail());
		String marcaA = "marca-a-" + UUID.randomUUID();
		crearProyectoConNombre(tokenA, marcaA);

		Usuario userB = crearUsuario(RolSistema.USUARIO);
		String tokenB = token(userB.getEmail());
		String marcaB = "marca-b-" + UUID.randomUUID();
		crearProyectoConNombre(tokenB, marcaB);

		String listaA = mockMvc.perform(
						get("/api/v1/proyectos?size=200").header("Authorization", "Bearer " + tokenA))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		assertThat(listaA).contains(marcaA);
		assertThat(listaA).doesNotContain(marcaB);

		// El administrador ve los dos. Se busca cada uno por su marca y no en la primera página: la base de los tests
		// es compartida y en la suite completa ya tiene más de 200 proyectos, así que "size=200" dejaba afuera a los
		// recién creados según el orden en que corrieran las clases.
		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		String tokenAdmin = token(admin.getEmail());
		for (String marca : List.of(marcaA, marcaB)) {
			String listaAdmin = mockMvc.perform(
							get("/api/v1/proyectos").param("q", marca).header("Authorization", "Bearer " + tokenAdmin))
					.andExpect(status().isOk())
					.andReturn()
					.getResponse()
					.getContentAsString();
			assertThat(listaAdmin).contains(marca);
		}
	}

	// El listado y el panel traen el progreso de cada proyecto (2026-09-16): cuántas sub-fases hay, cuántas se
	// aprobaron y cuántas se iniciaron (estado != null, aprobadas incluidas).
	@Test
	void listadoYPanelTraenElProgresoDeFases() throws Exception {
		Usuario operativo = crearUsuario(RolSistema.USUARIO);
		String tokenOperativo = token(operativo.getEmail());
		Long proyectoId = crearProyecto(tokenOperativo, "SENIOR", "[]");
		Usuario revisor = crearUsuario(RolSistema.USUARIO);
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + tokenOperativo)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"usuarioId\":%d,\"rol\":\"GERENTE\"}".formatted(revisor.getId())))
				.andExpect(status().isCreated());
		String tokenRevisor = token(revisor.getEmail());

		List<Fase> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId);
		// 1.1 aprobada, 1.2 preparada, el resto sin iniciar.
		mockMvc.perform(post("/api/v1/fases/" + fases.get(0).getId() + "/preparar").header("Authorization", "Bearer " + tokenOperativo));
		mockMvc.perform(post("/api/v1/fases/" + fases.get(0).getId() + "/revisar").header("Authorization", "Bearer " + tokenRevisor))
				.andExpect(status().isOk());
		Usuario socio = crearUsuario(RolSistema.USUARIO);
		// Con un gerente en el proyecto, el socio lo suma la dirección (revisión del 2026-11-29).
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + tokenRevisor)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"usuarioId\":%d,\"rol\":\"SOCIO\"}".formatted(socio.getId())))
				.andExpect(status().isCreated());
		mockMvc.perform(post("/api/v1/fases/" + fases.get(0).getId() + "/aprobar").header("Authorization", "Bearer " + token(socio.getEmail())))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/v1/fases/" + fases.get(1).getId() + "/preparar").header("Authorization", "Bearer " + tokenOperativo))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/proyectos").header("Authorization", "Bearer " + tokenOperativo))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].id").value(proyectoId))
				.andExpect(jsonPath("$.content[0].fasesTotal").value(12))
				.andExpect(jsonPath("$.content[0].fasesAprobadas").value(1))
				.andExpect(jsonPath("$.content[0].fasesIniciadas").value(2));

		mockMvc.perform(get("/api/v1/dashboard").header("Authorization", "Bearer " + tokenOperativo))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.proyectosRecientes[0].fasesAprobadas").value(1))
				.andExpect(jsonPath("$.proyectosRecientes[0].fasesIniciadas").value(2));
	}

	// V37 (auditoría, 2026-09-30): el listado avisa si al proyecto le falta el socio (nadie aprueba) o un gerente o
	// supervisor (nadie revisa). Así el aviso amarillo de /proyectos no tiene que pedir el equipo de cada proyecto.
	@Test
	void elListadoAvisaSiFaltaElSocioOElRevisor() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "SENIOR", "[]");

		mockMvc.perform(get("/api/v1/proyectos").header("Authorization", "Bearer " + token))
				.andExpect(jsonPath("$.content[0].id").value(proyectoId))
				.andExpect(jsonPath("$.content[0].faltaSocio").value(true))
				.andExpect(jsonPath("$.content[0].faltaRevisor").value(true));

		// El socio lo suma el creador (el proyecto todavía no tiene dirección); el supervisor, el socio (revisión del
		// 2026-11-29: con dirección, un rol de dirección lo da la dirección).
		String quienSuma = token;
		for (String rol : List.of("SOCIO", "SUPERVISOR")) {
			Usuario otro = crearUsuario(RolSistema.USUARIO);
			mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
							.header("Authorization", "Bearer " + quienSuma)
							.contentType(MediaType.APPLICATION_JSON)
							.content("{\"usuarioId\":%d,\"rol\":\"%s\"}".formatted(otro.getId(), rol)))
					.andExpect(status().isCreated());
			quienSuma = token(otro.getEmail());
		}
		mockMvc.perform(get("/api/v1/proyectos").header("Authorization", "Bearer " + token))
				.andExpect(jsonPath("$.content[0].faltaSocio").value(false))
				.andExpect(jsonPath("$.content[0].faltaRevisor").value(false));
		mockMvc.perform(get("/api/v1/dashboard").header("Authorization", "Bearer " + token))
				.andExpect(jsonPath("$.proyectosRecientes[0].faltaSocio").value(false));
	}

	private Long crearProyectoConDatos(String token, String nombre, String razonSocial) throws Exception {
		String body = """
				{"nombre":"%s","razonSocial":"%s","fechaInicio":"2026-01-01","fechaFin":"2026-06-30",\
				"horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-1","rolCreador":"GERENTE","miembros":[]}"""
				.formatted(nombre, razonSocial);
		String response = mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return ((Number) JsonPath.read(response, "$.id")).longValue();
	}

	private void crearProyectoConNombre(String token, String nombre) throws Exception {
		String body = """
				{"nombre":"%s","razonSocial":"Empresa","fechaInicio":"2026-01-01","fechaFin":"2026-06-30",\
				"horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-1","rolCreador":"GERENTE","miembros":[]}"""
				.formatted(nombre);
		mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated());
	}

	// Ciclo completo de gestión de miembros: agregar da 201, agregar el mismo usuario de nuevo da 409,
	// cambiar el rol de un miembro existente funciona (con un revisor, ya que PUT ahora lo exige), y
	// quitarlo lo saca de la lista.
	@Test
	void agregarMiembroDuplicadoConflicto_cambiarRol_quitarMiembro() throws Exception {
		// Creador operativo (no revisor) para que la baja final de "otro" no choque con el guard de
		// balance de roles (ver noSePuedeRomperElBalanceMinimoDeRoles) — acá no interesan los roles.
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "SENIOR", "[]");

		Usuario revisor = crearUsuario(RolSistema.USUARIO);
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"usuarioId\":%d,\"rol\":\"GERENTE\"}".formatted(revisor.getId())));
		String tokenRevisor = token(revisor.getEmail());

		Usuario otro = crearUsuario(RolSistema.USUARIO);
		String agregarJson = """
				{"usuarioId":%d,"rol":"JUNIOR"}""".formatted(otro.getId());

		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(agregarJson))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(agregarJson))
				.andExpect(status().isConflict());

		mockMvc.perform(put("/api/v1/proyectos/" + proyectoId + "/miembros/" + otro.getId())
						.header("Authorization", "Bearer " + tokenRevisor)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"rol":"SENIOR"}"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.rol").value("SENIOR"));

		// A otro miembro lo quita la dirección (revisión del 2026-11-29).
		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/miembros/" + otro.getId())
						.header("Authorization", "Bearer " + tokenRevisor))
				.andExpect(status().isNoContent());

		mockMvc.perform(
						get("/api/v1/proyectos/" + proyectoId + "/miembros").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2));
	}

	// El "Progreso %" mide sub-fases con contenido cargado (ya pasaron por PREPARADO), no aprobación —
	// prepara ambas sub-fases de la fase padre 1 sin aprobar ninguna y confirma que el progreso ya está al 100%.
	@Test
	void progresoMideContenidoPreparadoNoAprobacion() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "JUNIOR", "[]");

		String fasesJson = mockMvc.perform(
						get("/api/v1/proyectos/" + proyectoId + "/fases").header("Authorization", "Bearer " + token))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long fase11Id = ((Number) JsonPath.read(fasesJson, "$[0].fases[0].id")).longValue();
		Long fase12Id = ((Number) JsonPath.read(fasesJson, "$[0].fases[1].id")).longValue();

		mockMvc.perform(post("/api/v1/fases/" + fase11Id + "/preparar").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/v1/fases/" + fase12Id + "/preparar").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/fases").header("Authorization", "Bearer " + token))
				.andExpect(jsonPath("$[0].progresoPorcentaje").value(100))
				.andExpect(jsonPath("$[0].fases[0].estado").value("PREPARADO"))
				.andExpect(jsonPath("$[1].progresoPorcentaje").value(0));
	}

	// Separación de funciones (2026-09-20): el ADMINISTRADOR ve cualquier proyecto pero no firma nada en
	// uno donde no es miembro. Administrar el sistema no es lo mismo que hacer el trabajo de auditoría,
	// y el sistema le exige a sus usuarios que quien prepara no apruebe: sería incoherente que el
	// administrador se saltee esa regla en todos los proyectos a la vez.
	@Test
	void administradorLeeCualquierProyectoPeroNoEscribeEnUnoAjeno() throws Exception {
		Usuario duenio = crearUsuario(RolSistema.USUARIO);
		String tokenDuenio = token(duenio.getEmail());
		Long proyectoId = crearProyecto(tokenDuenio, "GERENTE", "[]");
		Long faseId = faseRepository.findByProyectoIdOrderByOrden(proyectoId).get(0).getId();

		String tokenAdmin = token(crearUsuario(RolSistema.ADMINISTRADOR).getEmail());

		// Lectura: entra sin ser miembro.
		mockMvc.perform(get("/api/v1/proyectos/" + proyectoId).header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/fases").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/fases/" + faseId + "/entorno-externo").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk());

		// Escritura: ninguna. Ni la máquina de estados, ni el contenido, ni el equipo.
		mockMvc.perform(post("/api/v1/fases/" + faseId + "/preparar").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/api/v1/fases/" + faseId + "/aprobar").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isForbidden());
		mockMvc.perform(put("/api/v1/fases/" + faseId + "/entorno-externo")
						.header("Authorization", "Bearer " + tokenAdmin)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"sectorEconomico":"No deberia guardarse","marcoRegulatorio":null,"marcoNormativo":null,\
								"factoresEconomicosActuales":null,"objetivosEstrategias":null,"competidores":[]}"""))
				.andExpect(status().isForbidden());
		mockMvc.perform(put("/api/v1/proyectos/" + proyectoId + "/miembros/" + duenio.getId())
						.header("Authorization", "Bearer " + tokenAdmin)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"rol":"JUNIOR"}"""))
				.andExpect(status().isForbidden());

		// La lectura no era un espejismo: el contenido sigue vacío después de los intentos.
		mockMvc.perform(get("/api/v1/fases/" + faseId + "/entorno-externo").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(jsonPath("$.sectorEconomico").doesNotExist());
	}

	// La excepción, y es deliberada: borrar un proyecto es administrativo (limpiar uno creado por
	// error), no trabajo de auditoría. Va escrita en el @PreAuthorize del endpoint, no en el pase
	// general, para que se lea donde se concede.
	@Test
	void administradorSiPuedeBorrarUnProyectoAjeno() throws Exception {
		String tokenDuenio = token(crearUsuario(RolSistema.USUARIO).getEmail());
		Long proyectoId = crearProyecto(tokenDuenio, "GERENTE", "[]");
		String tokenAdmin = token(crearUsuario(RolSistema.ADMINISTRADOR).getEmail());

		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId).header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isNoContent());
		assertThat(proyectoRepository.findById(proyectoId)).isEmpty();
	}

	// Si el proyecto ya tiene un revisor, no se puede degradar al único revisor (nadie podría revisar). Sacar al único
	// operativo sí se puede desde V37: cualquier miembro elabora, así que la regla ya no protegía nada.
	@Test
	void noSePuedeRomperElBalanceMinimoDeRoles() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "GERENTE", "[]");

		Usuario operativo = crearUsuario(RolSistema.USUARIO);
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"usuarioId\":%d,\"rol\":\"SENIOR\"}".formatted(operativo.getId())));

		// Sacar al único operativo ya no rompe nada (V37): quien queda puede elaborar. Se lo vuelve a agregar.
		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/miembros/" + operativo.getId())
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isNoContent());
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"usuarioId\":%d,\"rol\":\"SENIOR\"}".formatted(operativo.getId())))
				.andExpect(status().isCreated());

		// Degradar al único revisor a un rol operativo (quedarían dos operativos, cero revisores) — 409.
		//
		// Se llama al servicio, no al endpoint, y no por comodidad: desde el 2026-09-20 este camino NO
		// es alcanzable por HTTP. Cambiar el rol de un miembro exige ser revisor del proyecto; si hay un
		// solo revisor, el único que podría hacerlo es él mismo y cambiarse el rol a uno mismo ya está
		// bloqueado aparte (ver revisorNoPuedeCambiarsePropioRol). Antes lo alcanzaba un ADMINISTRADOR
		// por su pase libre, que ahora es de solo lectura. O sea que el guard de balance quedó como
		// defensa en profundidad: sigue siendo correcto y hay que probarlo, pero en su propio nivel.
		Long creadorId = creador.getId();
		assertThatThrownBy(
						() -> proyectoService.cambiarRolMiembro(proyectoId, creadorId, RolProyecto.JUNIOR, operativo.getId()))
				.isInstanceOf(BalanceMinimoRolException.class);

		// Con un segundo revisor, sacar a uno de los dos sigue funcionando (queda 1 revisor + 1 operativo).
		Usuario segundoRevisor = crearUsuario(RolSistema.USUARIO);
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"usuarioId\":%d,\"rol\":\"SUPERVISOR\"}".formatted(segundoRevisor.getId())));

		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/miembros/" + creador.getId())
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isNoContent());
	}

	// Desde que el socio revisa (2026-09-30), la regla protege al último que **puede revisar**: con un socio en el equipo
	// se puede sacar al único gerente, y entonces el socio pasa a ser el último y ya no se lo puede sacar.
	@Test
	void elSocioCuentaParaQueSiempreHayaQuienRevise() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "GERENTE", "[]");
		Usuario socio = crearUsuario(RolSistema.USUARIO);
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"usuarioId\":%d,\"rol\":\"SOCIO\"}".formatted(socio.getId())))
				.andExpect(status().isCreated());
		Usuario junior = crearUsuario(RolSistema.USUARIO);
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"usuarioId\":%d,\"rol\":\"JUNIOR\"}".formatted(junior.getId())))
				.andExpect(status().isCreated());

		// El único gerente se puede ir: queda el socio, que revisa.
		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/miembros/" + creador.getId())
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isNoContent());

		// Ahora el socio es el único que puede revisar: no se lo puede degradar (nadie revisaría).
		Long socioId = socio.getId();
		Long juniorId = junior.getId();
		assertThatThrownBy(() -> proyectoService.cambiarRolMiembro(proyectoId, socioId, RolProyecto.SENIOR, juniorId))
				.isInstanceOf(BalanceMinimoRolException.class)
				.hasMessageContaining("gerente, supervisor o socio");
	}

	// Un revisor no puede cambiarse su propio rol, aunque el cambio en sí no rompería el balance mínimo
	// (hay otro revisor de sobra) — es una restricción aparte, no un efecto secundario del guard de balance.
	@Test
	void revisorNoPuedeCambiarsePropioRol() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "GERENTE", "[]");

		Usuario otroRevisor = crearUsuario(RolSistema.USUARIO);
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"usuarioId\":%d,\"rol\":\"SUPERVISOR\"}".formatted(otroRevisor.getId())));

		mockMvc.perform(put("/api/v1/proyectos/" + proyectoId + "/miembros/" + creador.getId())
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"rol":"SUPERVISOR"}"""))
				.andExpect(status().isConflict());

		// El otro revisor sí puede cambiarle el rol al creador — la restricción es sobre el propio, no sobre el ajeno.
		String tokenOtroRevisor = token(otroRevisor.getEmail());
		mockMvc.perform(put("/api/v1/proyectos/" + proyectoId + "/miembros/" + creador.getId())
						.header("Authorization", "Bearer " + tokenOtroRevisor)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"rol":"SUPERVISOR"}"""))
				.andExpect(status().isOk());
	}

	// Cambiar el rol de un miembro exige revisor — un operativo (no revisor) recibe 403, mismo criterio que POST/DELETE.
	@Test
	void operativoNoPuedeCambiarRolDeUnMiembroDevuelve403() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "JUNIOR", "[]");

		Usuario otro = crearUsuario(RolSistema.USUARIO);
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"usuarioId\":%d,\"rol\":\"GERENTE\"}".formatted(otro.getId())));

		mockMvc.perform(put("/api/v1/proyectos/" + proyectoId + "/miembros/" + otro.getId())
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"rol":"SENIOR"}"""))
				.andExpect(status().isForbidden());
	}

	// Revisión del 2026-11-29 (#1): agregar miembros pedía solo ser miembro, y un JUNIOR sumaba una segunda cuenta suya
	// como SOCIO o GERENTE para aprobarse y calificarse. Con dirección en el proyecto, un rol de dirección solo lo da la
	// dirección; un operativo sigue sumando compañeros con roles operativos.
	@Test
	void unOperativoNoDaRolDeDireccionSiElProyectoYaTieneDireccion() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "GERENTE", "[]");
		Usuario junior = crearUsuario(RolSistema.USUARIO);
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"usuarioId\":%d,\"rol\":\"JUNIOR\"}".formatted(junior.getId())))
				.andExpect(status().isCreated());
		String tokenJunior = token(junior.getEmail());

		for (String rol : new String[] {"SOCIO", "GERENTE", "SUPERVISOR"}) {
			Usuario segundaCuenta = crearUsuario(RolSistema.USUARIO);
			mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
							.header("Authorization", "Bearer " + tokenJunior)
							.contentType(MediaType.APPLICATION_JSON)
							.content("{\"usuarioId\":%d,\"rol\":\"%s\"}".formatted(segundaCuenta.getId(), rol)))
					.andExpect(status().isForbidden())
					.andExpect(jsonPath("$.title").value("Rol de dirección"));
		}
		Usuario companero = crearUsuario(RolSistema.USUARIO);
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + tokenJunior)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"usuarioId\":%d,\"rol\":\"SENIOR\"}".formatted(companero.getId())))
				.andExpect(status().isCreated());
	}

	// Y quitaba a cualquiera, también al socio si quedaba un gerente. Ahora a otro lo quita la dirección; cada uno puede
	// quitarse a sí mismo.
	@Test
	void unOperativoNoQuitaAOtroPeroSiPuedeIrse() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "GERENTE", "[]");
		Usuario socio = crearUsuario(RolSistema.USUARIO);
		Usuario junior = crearUsuario(RolSistema.USUARIO);
		Usuario senior = crearUsuario(RolSistema.USUARIO);
		for (Object[] m : new Object[][] {{socio, "SOCIO"}, {junior, "JUNIOR"}, {senior, "SENIOR"}}) {
			mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
							.header("Authorization", "Bearer " + token)
							.contentType(MediaType.APPLICATION_JSON)
							.content("{\"usuarioId\":%d,\"rol\":\"%s\"}".formatted(((Usuario) m[0]).getId(), m[1])))
					.andExpect(status().isCreated());
		}
		String tokenJunior = token(junior.getEmail());

		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/miembros/" + socio.getId())
						.header("Authorization", "Bearer " + tokenJunior))
				.andExpect(status().isForbidden());
		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/miembros/" + senior.getId())
						.header("Authorization", "Bearer " + tokenJunior))
				.andExpect(status().isForbidden());
		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/miembros/" + junior.getId())
						.header("Authorization", "Bearer " + tokenJunior))
				.andExpect(status().isNoContent());
		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/miembros/" + senior.getId())
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isNoContent());
	}

	// No se puede quitar al último miembro de un proyecto — dejaría el proyecto huérfano (nadie podría
	// volver a agregar a nadie salvo ADMINISTRADOR). Con 2 miembros, sacar uno sigue funcionando igual que siempre.
	@Test
	void noSePuedeQuitarAlUltimoMiembro() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "GERENTE", "[]");

		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/miembros/" + creador.getId())
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isConflict());

		// SUPERVISOR (revisor, igual que el creador GERENTE) para no cruzarse con el guard de balance de
		// roles (ver noSePuedeRomperElBalanceMinimoDeRoles) — acá solo interesa el guard del último miembro.
		Usuario otro = crearUsuario(RolSistema.USUARIO);
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"usuarioId\":%d,\"rol\":\"SUPERVISOR\"}".formatted(otro.getId())));

		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId + "/miembros/" + creador.getId())
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isNoContent());
	}

	// Borrar el proyecto (físico) está restringido a un revisor (GERENTE/SUPERVISOR) — el creador operativo solo, no puede.
	@Test
	void eliminarProyectoRequiereRevisor() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "SENIOR", "[]");

		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId).header("Authorization", "Bearer " + token))
				.andExpect(status().isForbidden());

		Usuario revisor = crearUsuario(RolSistema.USUARIO);
		String agregarJson = """
				{"usuarioId":%d,"rol":"GERENTE"}""".formatted(revisor.getId());
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(agregarJson))
				.andExpect(status().isCreated());

		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId).header("Authorization", "Bearer " + token(revisor.getEmail())))
				.andExpect(status().isNoContent());
	}

	// fechaFin anterior a fechaInicio rechaza con 400 al crear el proyecto.
	@Test
	void crearProyectoConFechasInvalidasDevuelve400() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		String body = """
				{"nombre":"x","razonSocial":"y","fechaInicio":"2026-06-30","fechaFin":"2026-01-01",\
				"horasPresupuestadas":100,"moneda":"BOB","periodo":"2026-1","rolCreador":"GERENTE","miembros":[]}""";
		mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isBadRequest());
	}

	// q matchea por nombre, parcial. Se usa un ADMINISTRADOR para no depender del scoping de membresía en
	// este test puntual (eso se prueba aparte, más abajo).
	@Test
	void buscarProyectosPorQMatcheaNombre() throws Exception {
		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		String tokenAdmin = token(admin.getEmail());
		String marcador = UUID.randomUUID().toString();
		crearProyectoConDatos(tokenAdmin, "Buscable-" + marcador, "Empresa Genérica S.A.");

		mockMvc.perform(get("/api/v1/proyectos?q=" + marcador).header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].nombre").value("Buscable-" + marcador));
	}

	// q matchea por razonSocial, parcial — con un nombre que no tiene nada que ver con el marcador.
	@Test
	void buscarProyectosPorQMatcheaRazonSocial() throws Exception {
		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		String tokenAdmin = token(admin.getEmail());
		String marcador = UUID.randomUUID().toString();
		crearProyectoConDatos(tokenAdmin, "Nombre sin relación", "Razon-" + marcador);

		mockMvc.perform(get("/api/v1/proyectos?q=" + marcador).header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].razonSocial").value("Razon-" + marcador));
	}

	// q no distingue mayúsculas: se guarda en mayúsculas, se busca en minúsculas.
	@Test
	void busquedaDeProyectosEsCaseInsensitive() throws Exception {
		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		String tokenAdmin = token(admin.getEmail());
		String marcador = UUID.randomUUID().toString().toUpperCase();
		String nombre = "MAYUSCULA-" + marcador;
		crearProyectoConDatos(tokenAdmin, nombre, "Empresa");

		mockMvc.perform(get("/api/v1/proyectos?q=" + ("mayuscula-" + marcador).toLowerCase())
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].nombre").value(nombre));
	}

	// q ausente y q en blanco (espacios) deben dar exactamente el mismo total.
	@Test
	void qEnBlancoNoFiltraProyectos() throws Exception {
		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		String tokenAdmin = token(admin.getEmail());

		String sinFiltro = mockMvc.perform(get("/api/v1/proyectos").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		long totalSinFiltro = ((Number) JsonPath.read(sinFiltro, "$.page.totalElements")).longValue();

		String conQEnBlanco = mockMvc.perform(get("/api/v1/proyectos")
						.param("q", "   ")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		long totalConQEnBlanco = ((Number) JsonPath.read(conQEnBlanco, "$.page.totalElements")).longValue();

		assertThat(totalConQEnBlanco).isEqualTo(totalSinFiltro);
	}

	// estado filtra por EstadoProyecto — combinado con q para aislar del resto de proyectos ya
	// presentes en la base compartida entre clases de test.
	@Test
	void estadoFiltraProyectos() throws Exception {
		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		String tokenAdmin = token(admin.getEmail());
		String marcador = UUID.randomUUID().toString();
		Long porIniciarId = crearProyectoConDatos(tokenAdmin, "PorIniciar-" + marcador, "Empresa");
		Long enProcesoId = crearProyectoConDatos(tokenAdmin, "EnProceso-" + marcador, "Empresa");
		cambiarEstado(enProcesoId, EstadoProyecto.EN_PROCESO);

		mockMvc.perform(get("/api/v1/proyectos?q=" + marcador + "&estado=EN_PROCESO")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].id").value(enProcesoId))
				.andExpect(jsonPath("$.content[0].estado").value("EN_PROCESO"));

		// el otro estado (default POR_INICIAR) queda fuera del filtro anterior — confirma que no es casualidad.
		assertThat(porIniciarId).isNotEqualTo(enProcesoId);
	}

	// q y estado combinan: con ambos presentes, solo matchea quien cumple los dos a la vez.
	@Test
	void qYEstadoCombinanProyectos() throws Exception {
		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		String tokenAdmin = token(admin.getEmail());
		String marcador = UUID.randomUUID().toString();
		crearProyectoConDatos(tokenAdmin, "ComboPorIniciar-" + marcador, "Empresa");
		Long enRevisionId = crearProyectoConDatos(tokenAdmin, "ComboEnRevision-" + marcador, "Empresa");
		cambiarEstado(enRevisionId, EstadoProyecto.EN_REVISION);

		mockMvc.perform(get("/api/v1/proyectos?q=" + marcador + "&estado=EN_REVISION")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].nombre").value("ComboEnRevision-" + marcador));
	}

	// El filtro tiene que ir en la consulta, no recortarse en memoria después de paginar: con size=1 y
	// 3 proyectos que matchean el marcador, la página trae 1 elemento pero totalElements/totalPages
	// reflejan las 3 coincidencias reales.
	@Test
	void totalElementsDeProyectosReflejaElTotalFiltradoNoElTotalDeLaTabla() throws Exception {
		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		String tokenAdmin = token(admin.getEmail());
		String marcador = UUID.randomUUID().toString();
		crearProyectoConDatos(tokenAdmin, "Filtrado1-" + marcador, "Empresa");
		crearProyectoConDatos(tokenAdmin, "Filtrado2-" + marcador, "Empresa");
		crearProyectoConDatos(tokenAdmin, "Filtrado3-" + marcador, "Empresa");

		mockMvc.perform(get("/api/v1/proyectos?q=" + marcador + "&size=1").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.page.totalElements").value(3))
				.andExpect(jsonPath("$.page.totalPages").value(3));
	}

	// El caso crítico de seguridad: un usuario no-administrador que busca con q solo debe ver proyectos
	// donde es miembro, nunca uno ajeno aunque su nombre matchee el mismo marcador — el scoping de
	// membresía tiene que sobrevivir intacto a los filtros nuevos.
	@Test
	void usuarioNoAdministradorBuscandoSoloVeProyectosPropios() throws Exception {
		String marcador = UUID.randomUUID().toString();

		Usuario userA = crearUsuario(RolSistema.USUARIO);
		String tokenA = token(userA.getEmail());
		crearProyectoConDatos(tokenA, "Propio-" + marcador, "Empresa");

		Usuario userB = crearUsuario(RolSistema.USUARIO);
		String tokenB = token(userB.getEmail());
		crearProyectoConDatos(tokenB, "Ajeno-" + marcador, "Empresa"); // userA no es miembro de este

		mockMvc.perform(get("/api/v1/proyectos?q=" + marcador).header("Authorization", "Bearer " + tokenA))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].nombre").value("Propio-" + marcador));
	}

	// Mismo escenario, del lado de ADMINISTRADOR: sí ve el proyecto ajeno al buscar — el comportamiento
	// de "ADMINISTRADOR ve todo" no cambia con los filtros nuevos.
	@Test
	void administradorVeProyectosAjenosAlBuscar() throws Exception {
		String marcador = UUID.randomUUID().toString();

		Usuario userA = crearUsuario(RolSistema.USUARIO);
		crearProyectoConDatos(token(userA.getEmail()), "DeUnUsuarioComun-" + marcador, "Empresa");

		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		mockMvc.perform(get("/api/v1/proyectos?q=" + marcador).header("Authorization", "Bearer " + token(admin.getEmail())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].nombre").value("DeUnUsuarioComun-" + marcador));
	}

	private void cambiarEstado(Long proyectoId, EstadoProyecto estado) {
		Proyecto proyecto = proyectoRepository.findById(proyectoId).orElseThrow();
		proyecto.setEstado(estado);
		proyectoRepository.save(proyecto);
	}

	private Long crearProyectoConPeriodo(String token, String nombre, String periodo) throws Exception {
		String body = """
				{"nombre":"%s","razonSocial":"Empresa","fechaInicio":"2026-01-01","fechaFin":"2026-06-30",\
				"horasPresupuestadas":500,"moneda":"BOB","periodo":"%s","rolCreador":"GERENTE","miembros":[]}"""
				.formatted(nombre, periodo);
		String response = mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return ((Number) JsonPath.read(response, "$.id")).longValue();
	}

	// El CHECK de la base es la defensa real (no solo el @Pattern del DTO): un formato que no sea
	// "AAAA-N" con N en {1,2} lo rechaza directo en Postgres, sin importar por dónde se haya escrito.
	@Test
	void elCheckDeLaBaseRechazaFormatosInvalidos() {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		Proyecto proyecto = new Proyecto();
		proyecto.setNombre("x");
		proyecto.setRazonSocial("y");
		proyecto.setFechaInicio(LocalDate.of(2026, 1, 1));
		proyecto.setFechaFin(LocalDate.of(2026, 6, 30));
		proyecto.setMoneda(Moneda.BOB);
		proyecto.setCreadoPor(creador.getId());
		proyecto.setPeriodo("2026-3"); // N solo puede ser 1 o 2

		assertThatThrownBy(() -> proyectoRepository.saveAndFlush(proyecto))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	// periodo es obligatorio al crear (@NotBlank @Pattern en ProyectoCreateRequest) — sin él, 400;
	// con un formato válido, se guarda tal cual y se refleja en la respuesta.
	@Test
	void crearProyectoSinPeriodoDevuelve400YConPeriodoValidoFunciona() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());

		String sinPeriodo = """
				{"nombre":"x","razonSocial":"y","fechaInicio":"2026-01-01","fechaFin":"2026-06-30",\
				"horasPresupuestadas":500,"moneda":"BOB","rolCreador":"GERENTE","miembros":[]}""";
		mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(sinPeriodo))
				.andExpect(status().isBadRequest());

		String formatoInvalido = """
				{"nombre":"x","razonSocial":"y","fechaInicio":"2026-01-01","fechaFin":"2026-06-30",\
				"horasPresupuestadas":500,"moneda":"BOB","periodo":"Semestre 1","rolCreador":"GERENTE","miembros":[]}""";
		mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(formatoInvalido))
				.andExpect(status().isBadRequest());

		String body = """
				{"nombre":"x","razonSocial":"y","fechaInicio":"2026-01-01","fechaFin":"2026-06-30",\
				"horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-1","rolCreador":"GERENTE","miembros":[]}""";
		mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.periodo").value("2026-1"));
	}

	// periodo filtra exactamente esa cohorte — combinado con q para aislar de otros proyectos ya
	// presentes en la base compartida entre clases de test.
	@Test
	void periodoFiltraProyectos() throws Exception {
		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		String tokenAdmin = token(admin.getEmail());
		String marcador = UUID.randomUUID().toString();
		crearProyectoConPeriodo(tokenAdmin, "Cohorte2026-1-" + marcador, "2026-1");
		crearProyectoConPeriodo(tokenAdmin, "Cohorte2026-2-" + marcador, "2026-2");

		mockMvc.perform(get("/api/v1/proyectos?q=" + marcador + "&periodo=2026-1")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].nombre").value("Cohorte2026-1-" + marcador))
				.andExpect(jsonPath("$.content[0].periodo").value("2026-1"));
	}

	// q, estado y periodo combinan (AND): solo matchea quien cumple los tres a la vez.
	@Test
	void qEstadoYPeriodoCombinan() throws Exception {
		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		String tokenAdmin = token(admin.getEmail());
		String marcador = UUID.randomUUID().toString();
		Long objetivoId = crearProyectoConPeriodo(tokenAdmin, "Combo-" + marcador, "2026-1");
		cambiarEstado(objetivoId, EstadoProyecto.EN_PROCESO);
		// mismo periodo, mismo marcador de q, pero otro estado — no debe matchear el filtro combinado
		Long otroEstadoId = crearProyectoConPeriodo(tokenAdmin, "Combo-" + marcador + "-b", "2026-1");
		// mismo estado y marcador, pero otro periodo — tampoco debe matchear
		Long otroPeriodoId = crearProyectoConPeriodo(tokenAdmin, "Combo-" + marcador + "-c", "2026-2");
		cambiarEstado(otroPeriodoId, EstadoProyecto.EN_PROCESO);

		mockMvc.perform(get("/api/v1/proyectos?q=" + marcador + "&estado=EN_PROCESO&periodo=2026-1")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].id").value(objetivoId));

		assertThat(otroEstadoId).isNotEqualTo(objetivoId);
		assertThat(otroPeriodoId).isNotEqualTo(objetivoId);
	}

	// El filtro de periodo va en la consulta, no se recorta en memoria: con size=1 y 3 proyectos del
	// mismo periodo+marcador, la página trae 1 pero totalElements/totalPages reflejan las 3 reales.
	@Test
	void totalElementsConFiltroDePeriodoReflejaElTotalFiltrado() throws Exception {
		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		String tokenAdmin = token(admin.getEmail());
		String marcador = UUID.randomUUID().toString();
		crearProyectoConPeriodo(tokenAdmin, "P1-" + marcador, "2026-1");
		crearProyectoConPeriodo(tokenAdmin, "P2-" + marcador, "2026-1");
		crearProyectoConPeriodo(tokenAdmin, "P3-" + marcador, "2026-1");

		mockMvc.perform(get("/api/v1/proyectos?q=" + marcador + "&periodo=2026-1&size=1")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.page.totalElements").value(3))
				.andExpect(jsonPath("$.page.totalPages").value(3));
	}

	// Mismo cuidado de seguridad que con q y estado: un usuario no-administrador filtrando por periodo
	// no debe ver un proyecto ajeno del mismo periodo.
	@Test
	void usuarioNoAdministradorFiltrandoPorPeriodoNoVeProyectosAjenos() throws Exception {
		String marcador = UUID.randomUUID().toString();

		Usuario userA = crearUsuario(RolSistema.USUARIO);
		String tokenA = token(userA.getEmail());
		crearProyectoConPeriodo(tokenA, "Propio-" + marcador, "2026-1");

		Usuario userB = crearUsuario(RolSistema.USUARIO);
		crearProyectoConPeriodo(token(userB.getEmail()), "Ajeno-" + marcador, "2026-1"); // userA no es miembro

		mockMvc.perform(get("/api/v1/proyectos?q=" + marcador + "&periodo=2026-1")
						.header("Authorization", "Bearer " + tokenA))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].nombre").value("Propio-" + marcador));
	}

	// GET /proyectos/periodos: valores distintos, ordenados descendente (más reciente primero), sin
	// nulos — aunque exista un proyecto con periodo=null (caso legado, no alcanzable vía la API desde
	// que periodo es obligatorio al crear, forzado acá directo por repositorio).
	@Test
	void listarPeriodosOrdenaDescendenteYExcluyeNulos() throws Exception {
		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		String tokenAdmin = token(admin.getEmail());
		String marcador = UUID.randomUUID().toString();
		// Periodos fijos, muy en el futuro para no colisionar con los que ya existen en la base
		// compartida entre clases de test — /periodos no filtra por q, así que se valida el orden
		// relativo entre estos tres, no la lista completa. El "legado" es un cuarto proyecto aparte
		// (no uno de los tres que se verifican) para no anular el mismo valor que después se busca.
		Long legadoId = crearProyectoConPeriodo(tokenAdmin, "Legado-" + marcador, "2098-1");
		Proyecto proyectoLegado = proyectoRepository.findById(legadoId).orElseThrow();
		proyectoLegado.setPeriodo(null);
		proyectoRepository.save(proyectoLegado);

		crearProyectoConPeriodo(tokenAdmin, "A-" + marcador, "2099-1");
		crearProyectoConPeriodo(tokenAdmin, "B-" + marcador, "2099-2");
		crearProyectoConPeriodo(tokenAdmin, "C-" + marcador, "2100-1");

		String periodosJson = mockMvc.perform(
						get("/api/v1/proyectos/periodos").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		List<String> periodos = JsonPath.read(periodosJson, "$");

		assertThat(periodos).doesNotContainNull();
		assertThat(periodos).doesNotContain("2098-1"); // el que se anuló no debe aparecer
		assertThat(periodos).contains("2099-1", "2099-2", "2100-1");
		int idx2100 = periodos.indexOf("2100-1");
		int idx20992 = periodos.indexOf("2099-2");
		int idx20991 = periodos.indexOf("2099-1");
		assertThat(idx2100).isLessThan(idx20992);
		assertThat(idx20992).isLessThan(idx20991);
	}

	// --- Fix: DELETE /proyectos/{id} fallaba con 500 en cualquier proyecto con actividad ---

	// Con las FK de notificacion/auditoria_log/rag_consulta_log arregladas en V11, un proyecto con
	// notificaciones (preparar una fase notifica al revisor) y con evidencias subidas se puede borrar
	// sin explotar — antes bastaba con eso para volverlo imborrable (500 crudo).
	@Test
	void eliminarProyectoConNotificacionesYEvidenciasFunciona() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "SENIOR", "[]");

		Usuario revisor = crearUsuario(RolSistema.USUARIO);
		String tokenRevisor = token(revisor.getEmail());
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"usuarioId\":%d,\"rol\":\"GERENTE\"}".formatted(revisor.getId())));

		List<Fase> fases = faseRepository.findByProyectoIdOrderByOrden(proyectoId);
		Long fase11Id = fases.get(0).getId();

		// preparar genera notificacion (al revisor) + fase_historial — sin aprobar, para no chocar con
		// el guard de fases aprobadas (se prueba aparte).
		mockMvc.perform(post("/api/v1/fases/" + fase11Id + "/preparar").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk());

		MockMultipartFile archivo = new MockMultipartFile("archivo", "respaldo.pdf", "application/pdf", "contenido".getBytes());
		mockMvc.perform(multipart("/api/v1/evidencias")
						.file(archivo)
						.param("faseId", fase11Id.toString())
						.param("contexto", "OTRO")
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isCreated());

		// borrar requiere revisor (esRevisor) — el creador operativo (SENIOR) no puede, el revisor sí.
		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId).header("Authorization", "Bearer " + tokenRevisor))
				.andExpect(status().isNoContent());
	}

	// El registro de auditoría del borrado tiene que sobrevivir al borrado del proyecto que audita —
	// proyecto_id queda en null (no hay forma de que apunte a un id que ya no existe), pero el id
	// borrado sigue quedando trazado en el detalle JSON del log.
	@Test
	void eliminarProyectoDejaAuditoriaLogConProyectoIdNulo() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "GERENTE", "[]");

		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId).header("Authorization", "Bearer " + token))
				.andExpect(status().isNoContent());

		List<AuditoriaLog> logsDeEliminacion = auditoriaLogRepository.findByAccion("PROYECTO_ELIMINADO");
		assertThat(logsDeEliminacion)
				.anySatisfy(log -> {
					// jsonb normaliza el texto al guardarlo (espacio después de ":") — no se compara
					// contra el string armado a mano en el aspecto, sino contra su forma canónica en Postgres.
					assertThat(log.getDetalle()).contains("\"id\": " + proyectoId);
					assertThat(log.getProyectoId()).isNull();
				});
	}

	// Trabajo terminado y calificado de un estudiante no se borra: si alguna fase del proyecto ya
	// está APROBADO, DELETE rechaza con 409 en vez de borrar.
	@Test
	void noSePuedeEliminarProyectoConFaseAprobada() throws Exception {
		Usuario creador = crearUsuario(RolSistema.USUARIO);
		String token = token(creador.getEmail());
		Long proyectoId = crearProyecto(token, "SENIOR", "[]");

		Usuario revisor = crearUsuario(RolSistema.USUARIO);
		String tokenRevisor = token(revisor.getEmail());
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
				.header("Authorization", "Bearer " + token)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"usuarioId\":%d,\"rol\":\"GERENTE\"}".formatted(revisor.getId())));

		Long fase11Id = faseRepository.findByProyectoIdOrderByOrden(proyectoId).get(0).getId();
		mockMvc.perform(post("/api/v1/fases/" + fase11Id + "/preparar").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk());
		mockMvc.perform(post("/api/v1/fases/" + fase11Id + "/revisar").header("Authorization", "Bearer " + tokenRevisor))
				.andExpect(status().isOk());
		Usuario socio = crearUsuario(RolSistema.USUARIO);
		mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
						.header("Authorization", "Bearer " + tokenRevisor)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"usuarioId\":%d,\"rol\":\"SOCIO\"}".formatted(socio.getId())))
				.andExpect(status().isCreated());
		mockMvc.perform(post("/api/v1/fases/" + fase11Id + "/aprobar").header("Authorization", "Bearer " + token(socio.getEmail())))
				.andExpect(status().isOk());

		// borrar requiere revisor — con el revisor real (no el operativo) para que el 409 venga del
		// guard de fases aprobadas y no de un 403 de autorización.
		mockMvc.perform(delete("/api/v1/proyectos/" + proyectoId).header("Authorization", "Bearer " + tokenRevisor))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Proyecto con fases aprobadas"));

		// el proyecto sigue existiendo
		mockMvc.perform(get("/api/v1/proyectos/" + proyectoId).header("Authorization", "Bearer " + token))
				.andExpect(status().isOk());
	}

	// --- Fix: filtrar los proyectos sin período asignado (periodo=SIN_PERIODO) ---

	// periodo=SIN_PERIODO trae solo los proyectos con periodo IS NULL (legados, de antes de que
	// existiera el campo) — no alcanzables vía la API desde que periodo es obligatorio al crear,
	// forzado acá directo por repositorio.
	@Test
	void sinPeriodoTraeSoloLosProyectosSinPeriodoAsignado() throws Exception {
		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		String tokenAdmin = token(admin.getEmail());
		String marcador = UUID.randomUUID().toString();

		Long conPeriodoId = crearProyectoConPeriodo(tokenAdmin, "ConPeriodo-" + marcador, "2026-1");
		Long sinPeriodoId = crearProyectoConPeriodo(tokenAdmin, "SinPeriodo-" + marcador, "2026-1");
		Proyecto legado = proyectoRepository.findById(sinPeriodoId).orElseThrow();
		legado.setPeriodo(null);
		proyectoRepository.save(legado);

		mockMvc.perform(get("/api/v1/proyectos?q=" + marcador + "&periodo=SIN_PERIODO")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].id").value(sinPeriodoId));

		assertThat(conPeriodoId).isNotEqualTo(sinPeriodoId);
	}

	// El filtro va en la consulta: con size=1 y 3 proyectos sin período (mismo marcador), la página
	// trae 1 pero totalElements/totalPages reflejan las 3 coincidencias reales.
	@Test
	void sinPeriodoTotalElementsReflejaElTotalFiltrado() throws Exception {
		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		String tokenAdmin = token(admin.getEmail());
		String marcador = UUID.randomUUID().toString();

		for (int i = 0; i < 3; i++) {
			Long id = crearProyectoConPeriodo(tokenAdmin, "SinPeriodo" + i + "-" + marcador, "2026-1");
			Proyecto proyecto = proyectoRepository.findById(id).orElseThrow();
			proyecto.setPeriodo(null);
			proyectoRepository.save(proyecto);
		}

		mockMvc.perform(get("/api/v1/proyectos?q=" + marcador + "&periodo=SIN_PERIODO&size=1")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.page.totalElements").value(3))
				.andExpect(jsonPath("$.page.totalPages").value(3));
	}

	// Mismo cuidado de seguridad de siempre: un usuario no-administrador usando periodo=SIN_PERIODO no
	// ve un proyecto ajeno sin período, aunque su nombre matchee el marcador.
	@Test
	void usuarioNoAdministradorConSinPeriodoNoVeProyectosAjenos() throws Exception {
		String marcador = UUID.randomUUID().toString();

		Usuario userA = crearUsuario(RolSistema.USUARIO);
		String tokenA = token(userA.getEmail());
		Long propioId = crearProyectoConPeriodo(tokenA, "Propio-" + marcador, "2026-1");
		Proyecto propio = proyectoRepository.findById(propioId).orElseThrow();
		propio.setPeriodo(null);
		proyectoRepository.save(propio);

		Usuario userB = crearUsuario(RolSistema.USUARIO);
		Long ajenoId = crearProyectoConPeriodo(token(userB.getEmail()), "Ajeno-" + marcador, "2026-1");
		Proyecto ajeno = proyectoRepository.findById(ajenoId).orElseThrow();
		ajeno.setPeriodo(null);
		proyectoRepository.save(ajeno);

		mockMvc.perform(get("/api/v1/proyectos?q=" + marcador + "&periodo=SIN_PERIODO")
						.header("Authorization", "Bearer " + tokenA))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].id").value(propioId));
	}

	/**
	 * V71: cada miembro declara su independencia por sí mismo. Pendiente al entrar; con una situación, el texto es
	 * obligatorio y solo lo ven el propio miembro, la dirección y el administrador; el administrador sin ser miembro no
	 * declara; queda en la bitácora del proyecto, sin el texto.
	 */
	@Test
	void cadaMiembroDeclaraSuIndependenciaYLaSituacionSoloLaVeLaDireccion() throws Exception {
		Usuario gerente = crearUsuario(RolSistema.USUARIO);
		Usuario senior = crearUsuario(RolSistema.USUARIO);
		Usuario junior = crearUsuario(RolSistema.USUARIO);
		String tokenGerente = token(gerente.getEmail());
		String tokenSenior = token(senior.getEmail());
		String tokenJunior = token(junior.getEmail());
		Long proyectoId = crearProyecto(tokenGerente, "GERENTE", "[]");
		for (Usuario u : List.of(senior, junior)) {
			mockMvc.perform(post("/api/v1/proyectos/" + proyectoId + "/miembros")
							.header("Authorization", "Bearer " + tokenGerente)
							.contentType(MediaType.APPLICATION_JSON)
							.content("{\"usuarioId\":%d,\"rol\":\"%s\"}".formatted(u.getId(), u == senior ? "SENIOR" : "JUNIOR")))
					.andExpect(status().isCreated());
		}
		String independencia = "/api/v1/proyectos/" + proyectoId + "/independencia";
		String miembros = "/api/v1/proyectos/" + proyectoId + "/miembros";

		// Al entrar, pendiente.
		mockMvc.perform(get(miembros).header("Authorization", "Bearer " + tokenGerente))
				.andExpect(jsonPath("$[?(@.usuarioId == %d)].independenciaDeclaradaEn".formatted(senior.getId())).value(
						org.hamcrest.Matchers.contains(org.hamcrest.Matchers.nullValue())));

		// Con situación, el texto es obligatorio.
		mockMvc.perform(put(independencia).header("Authorization", "Bearer " + tokenSenior)
						.contentType(MediaType.APPLICATION_JSON).content("{\"conSituacion\":true,\"situacion\":\"  \"}"))
				.andExpect(status().isBadRequest());
		mockMvc.perform(put(independencia).header("Authorization", "Bearer " + tokenSenior)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"conSituacion\":true,\"situacion\":\"  Mi hermano es contador de la entidad  \"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.independenciaConSituacion").value(true))
				.andExpect(jsonPath("$.independenciaSituacion").value("Mi hermano es contador de la entidad"));
		mockMvc.perform(put(independencia).header("Authorization", "Bearer " + tokenJunior)
						.contentType(MediaType.APPLICATION_JSON).content("{\"conSituacion\":false,\"situacion\":\"ignorado\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.independenciaConSituacion").value(false))
				.andExpect(jsonPath("$.independenciaSituacion").doesNotExist());

		// El gerente ve el texto; el junior solo que hay una situación.
		String deSenior = "$[?(@.usuarioId == %d)]".formatted(senior.getId());
		mockMvc.perform(get(miembros).header("Authorization", "Bearer " + tokenGerente))
				.andExpect(jsonPath(deSenior + ".independenciaSituacion")
						.value(org.hamcrest.Matchers.contains("Mi hermano es contador de la entidad")));
		mockMvc.perform(get(miembros).header("Authorization", "Bearer " + tokenJunior))
				.andExpect(jsonPath(deSenior + ".independenciaConSituacion").value(org.hamcrest.Matchers.contains(true)))
				.andExpect(jsonPath(deSenior + ".independenciaSituacion")
						.value(org.hamcrest.Matchers.contains(org.hamcrest.Matchers.nullValue())));

		// El administrador lee todo, pero no declara por nadie; quien no es del proyecto, tampoco.
		String tokenAdmin = token(crearUsuario(RolSistema.ADMINISTRADOR).getEmail());
		mockMvc.perform(get(miembros).header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(jsonPath(deSenior + ".independenciaSituacion")
						.value(org.hamcrest.Matchers.contains("Mi hermano es contador de la entidad")));
		mockMvc.perform(put(independencia).header("Authorization", "Bearer " + tokenAdmin)
						.contentType(MediaType.APPLICATION_JSON).content("{\"conSituacion\":false}"))
				.andExpect(status().isForbidden());
		String tokenAjeno = token(crearUsuario(RolSistema.USUARIO).getEmail());
		mockMvc.perform(put(independencia).header("Authorization", "Bearer " + tokenAjeno)
						.contentType(MediaType.APPLICATION_JSON).content("{\"conSituacion\":false}"))
				.andExpect(status().isForbidden());

		// En la bitácora del proyecto, sin el texto de la situación.
		mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/actividad").header("Authorization", "Bearer " + tokenGerente))
				.andExpect(status().isOk())
				.andExpect(content -> assertThat(content.getResponse().getContentAsString())
						.contains("INDEPENDENCIA_DECLARADA")
						.doesNotContain("Mi hermano es contador"));
	}
}
