package bo.edu.ucb.saducb.common.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.modules.notificacion.repository.NotificacionRepository;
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
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Bitácora de administración (2026-09-20).
 *
 * <p>Hasta esta fecha, crear un usuario, cambiarle el rol o suspenderlo no dejaba <b>ningún</b>
 * rastro: {@code auditoria_log} existía y solo la escribían cuatro acciones de fase y proyecto, y
 * no había forma de leerla desde el sistema. Estos tests fijan las dos mitades del arreglo —que se
 * registre y que se pueda leer— y, sobre todo, que el registro <b>no</b> se lleve la contraseña.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class AuditoriaControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private AuditoriaLogRepository auditoriaLogRepository;

	@Autowired
	private NotificacionRepository notificacionRepository;

	private Usuario crearUsuario(RolSistema rol) {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario " + rol);
		usuario.setEmail("audit-" + UUID.randomUUID() + "@ucb.edu.bo");
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(rol);
		usuario.setActivo(true);
		return usuarioRepository.save(usuario);
	}

	private String token(String email) throws Exception {
		String body = mockMvc.perform(post("/api/v1/auth/login")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"%s","password":"%s"}""".formatted(email, PASSWORD)))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return JsonPath.read(body, "$.accessToken");
	}

	/**
	 * El test más importante del archivo: el alta recibe la contraseña en el request y la bitácora es,
	 * justamente, lo que más gente va a poder leer. Antes de este cambio, anotar el método con
	 * {@code @Auditable} habría volcado el {@code toString()} del DTO —contraseña incluida— en la
	 * tabla. Se busca la contraseña en el detalle Y en toda la fila, no solo en una clave concreta.
	 */
	@Test
	void crearUsuarioSeRegistraYElDetalleNoLlevaLaContrasena() throws Exception {
		String tokenAdmin = token(crearUsuario(RolSistema.ADMINISTRADOR).getEmail());
		String email = "nuevo-" + UUID.randomUUID() + "@ucb.edu.bo";
		String passwordDelAlta = "secreto12345";

		mockMvc.perform(post("/api/v1/usuarios")
						.header("Authorization", "Bearer " + tokenAdmin)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"nombre":"Nuevo","email":"%s","password":"%s","rolSistema":"USUARIO"}"""
								.formatted(email, passwordDelAlta)))
				.andExpect(status().isCreated());

		List<AuditoriaLog> registros = auditoriaLogRepository.findByAccion("USUARIO_CREADO");
		AuditoriaLog registro = registros.stream()
				.filter(r -> r.getDetalle() != null && r.getDetalle().contains(email))
				.findFirst()
				.orElseThrow();
		// Se lee con JsonPath y no comparando texto: la columna es JSONB y Postgres la devuelve
		// normalizada (con espacios y las claves en otro orden), así que un assert sobre la cadena
		// cruda probaría el formato de Postgres en vez del contenido.
		assertThat(JsonPath.<String>read(registro.getDetalle(), "$.rol")).isEqualTo("USUARIO");
		assertThat(JsonPath.<String>read(registro.getDetalle(), "$.email")).isEqualTo(email);
		assertThat(registro.getDetalle()).doesNotContain(passwordDelAlta);
		assertThat(registro.toString()).doesNotContain(passwordDelAlta);
		assertThat(registro.getUsuarioId()).isNotNull();
	}

	/** La bitácora cuenta de qué rol a cuál: eso obliga a leer el valor anterior antes de escribir. */
	@Test
	void cambiarElRolRegistraElValorAnteriorYElNuevo() throws Exception {
		String tokenAdmin = token(crearUsuario(RolSistema.ADMINISTRADOR).getEmail());
		Usuario victima = crearUsuario(RolSistema.USUARIO);

		mockMvc.perform(put("/api/v1/usuarios/" + victima.getId())
						.header("Authorization", "Bearer " + tokenAdmin)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"nombre":"Ascendido","email":"%s","rolSistema":"ADMINISTRADOR","activo":true}"""
								.formatted(victima.getEmail())))
				.andExpect(status().isOk());

		AuditoriaLog registro = auditoriaLogRepository.findByAccion("USUARIO_ROL_CAMBIADO").stream()
				.filter(r -> r.getDetalle() != null && r.getDetalle().contains(victima.getEmail()))
				.findFirst()
				.orElseThrow();
		assertThat(JsonPath.<String>read(registro.getDetalle(), "$.de")).isEqualTo("USUARIO");
		assertThat(JsonPath.<String>read(registro.getDetalle(), "$.a")).isEqualTo("ADMINISTRADOR");
	}

	/**
	 * Un cambio que no toca ni el rol ni el estado (renombrar) no ensucia la bitácora: si cada PUT
	 * dejara una fila, lo importante quedaría enterrado entre correcciones de tipeo.
	 */
	@Test
	void renombrarSinCambiarRolNiEstadoNoRegistraNada() throws Exception {
		String tokenAdmin = token(crearUsuario(RolSistema.ADMINISTRADOR).getEmail());
		Usuario usuario = crearUsuario(RolSistema.USUARIO);
		long antes = auditoriaLogRepository.count();

		mockMvc.perform(put("/api/v1/usuarios/" + usuario.getId())
						.header("Authorization", "Bearer " + tokenAdmin)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"nombre":"Nombre corregido","email":"%s","rolSistema":"USUARIO","activo":true}"""
								.formatted(usuario.getEmail())))
				.andExpect(status().isOk());

		assertThat(auditoriaLogRepository.count()).isEqualTo(antes);
	}

	/**
	 * Suspender a un administrador avisa a los <b>demás</b> administradores activos: registrar no
	 * alcanza si nadie mira el registro. No se le avisa a quien ejecutó la acción (ya lo sabe) ni al
	 * afectado, que se entera al intentar entrar.
	 */
	@Test
	void suspenderAUnAdministradorAvisaALosDemasYNoAlAutor() throws Exception {
		Usuario autor = crearUsuario(RolSistema.ADMINISTRADOR);
		Usuario testigo = crearUsuario(RolSistema.ADMINISTRADOR);
		Usuario afectado = crearUsuario(RolSistema.ADMINISTRADOR);
		String tokenAutor = token(autor.getEmail());

		long antesTestigo = notificacionRepository.findByUsuarioIdOrderByCreadoEnDesc(testigo.getId(), Pageable.unpaged())
				.getTotalElements();
		long antesAutor = notificacionRepository.findByUsuarioIdOrderByCreadoEnDesc(autor.getId(), Pageable.unpaged())
				.getTotalElements();

		mockMvc.perform(delete("/api/v1/usuarios/" + afectado.getId())
						.header("Authorization", "Bearer " + tokenAutor))
				.andExpect(status().isNoContent());

		var delTestigo = notificacionRepository.findByUsuarioIdOrderByCreadoEnDesc(testigo.getId(), Pageable.unpaged());
		assertThat(delTestigo.getTotalElements()).isEqualTo(antesTestigo + 1);
		assertThat(delTestigo.getContent().get(0).getMensaje())
				.contains(autor.getEmail())
				.contains(afectado.getEmail())
				.contains("suspendió");
		// Un aviso del sistema no cuelga de ningún proyecto: es el primero así, y el frontend lo trata
		// como un aviso que se lee y no navega a ningún lado (lib/notificaciones).
		assertThat(delTestigo.getContent().get(0).getProyectoId()).isNull();

		assertThat(notificacionRepository.findByUsuarioIdOrderByCreadoEnDesc(autor.getId(), Pageable.unpaged())
						.getTotalElements())
				.isEqualTo(antesAutor);
	}

	/** Tocar a un usuario común no dispara ningún aviso: la campana es para lo que cambia el poder. */
	@Test
	void suspenderAUnUsuarioComunNoAvisaANadie() throws Exception {
		Usuario autor = crearUsuario(RolSistema.ADMINISTRADOR);
		Usuario testigo = crearUsuario(RolSistema.ADMINISTRADOR);
		Usuario comun = crearUsuario(RolSistema.USUARIO);
		long antes = notificacionRepository.findByUsuarioIdOrderByCreadoEnDesc(testigo.getId(), Pageable.unpaged())
				.getTotalElements();

		mockMvc.perform(delete("/api/v1/usuarios/" + comun.getId())
						.header("Authorization", "Bearer " + token(autor.getEmail())))
				.andExpect(status().isNoContent());

		assertThat(notificacionRepository.findByUsuarioIdOrderByCreadoEnDesc(testigo.getId(), Pageable.unpaged())
						.getTotalElements())
				.isEqualTo(antes);
		assertThat(auditoriaLogRepository.findByAccion("USUARIO_DESACTIVADO")).isNotEmpty();
	}

	@Test
	void listarLaBitacoraDevuelveElCorreoDeQuienHizoLaAccionYFiltra() throws Exception {
		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		String tokenAdmin = token(admin.getEmail());
		Usuario victima = crearUsuario(RolSistema.USUARIO);

		mockMvc.perform(delete("/api/v1/usuarios/" + victima.getId())
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/v1/auditoria")
						.header("Authorization", "Bearer " + tokenAdmin)
						.param("usuarioId", admin.getId().toString())
						.param("accion", "USUARIO_DESACTIVADO"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].accion").value("USUARIO_DESACTIVADO"))
				.andExpect(jsonPath("$.content[0].usuarioEmail").value(admin.getEmail()))
				.andExpect(jsonPath("$.content[0].detalle").value(org.hamcrest.Matchers.containsString(victima.getEmail())));

		// El filtro por acción excluye de verdad: pedir otra no devuelve la fila anterior.
		mockMvc.perform(get("/api/v1/auditoria")
						.header("Authorization", "Bearer " + tokenAdmin)
						.param("usuarioId", admin.getId().toString())
						.param("accion", "FASE_APROBADA"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.length()").value(0));
	}

	/**
	 * La primera página trae lo más reciente. Sin un orden por defecto, Spring pagina sin
	 * {@code ORDER BY} y Postgres devuelve lo más antiguo primero: con miles de filas, lo que acaba de
	 * pasar queda en la última página y la pantalla parece vacía de novedades. Se encontró
	 * verificando en el navegador, no en los tests.
	 */
	@Test
	void laPrimeraPaginaTraeLoMasReciente() throws Exception {
		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		String tokenAdmin = token(admin.getEmail());
		Usuario victima = crearUsuario(RolSistema.USUARIO);

		mockMvc.perform(delete("/api/v1/usuarios/" + victima.getId())
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/v1/auditoria").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].accion").value("USUARIO_DESACTIVADO"))
				.andExpect(jsonPath("$.content[0].usuarioEmail").value(admin.getEmail()));
	}

	/**
	 * Filtro por autor, con texto parcial sobre nombre o correo. Es lo que permite responder "qué hizo
	 * esta persona" sin conocer su id.
	 */
	@Test
	void filtraPorElNombreOElCorreoDeQuienHizoLaAccion() throws Exception {
		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		Usuario otroAdmin = crearUsuario(RolSistema.ADMINISTRADOR);
		Usuario victima = crearUsuario(RolSistema.USUARIO);
		Usuario otraVictima = crearUsuario(RolSistema.USUARIO);

		mockMvc.perform(delete("/api/v1/usuarios/" + victima.getId())
				.header("Authorization", "Bearer " + token(admin.getEmail())));
		mockMvc.perform(delete("/api/v1/usuarios/" + otraVictima.getId())
				.header("Authorization", "Bearer " + token(otroAdmin.getEmail())));

		// El correo lleva un UUID, así que un fragmento suyo identifica a una sola persona.
		String fragmento = admin.getEmail().substring(6, 20);
		mockMvc.perform(get("/api/v1/auditoria")
						.header("Authorization", "Bearer " + token(admin.getEmail()))
						.param("q", fragmento))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].usuarioEmail").value(admin.getEmail()))
				.andExpect(jsonPath("$.content[*].usuarioId",
						org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is(admin.getId().intValue()))));
	}

	/**
	 * Filtro "solo administradores". Deja fuera lo que hizo un usuario común — en un sistema donde la
	 * mayor parte del registro son transiciones de fase de estudiantes, es lo que hace legible la
	 * pantalla cuando se busca actividad administrativa.
	 *
	 * <p>Filtra por el rol que la persona tiene **hoy**: la bitácora guarda el id del autor, no su rol
	 * de entonces. El test lo deja explícito ascendiendo a la víctima al final.
	 */
	@Test
	void filtraSoloLasAccionesDeQuienesHoySonAdministradores() throws Exception {
		Usuario admin = crearUsuario(RolSistema.ADMINISTRADOR);
		String tokenAdmin = token(admin.getEmail());
		Usuario comun = crearUsuario(RolSistema.USUARIO);
		String tokenComun = token(comun.getEmail());

		// Acción de un usuario común: crea un proyecto y prepara su primera fase.
		String proyecto = mockMvc.perform(post("/api/v1/proyectos")
						.header("Authorization", "Bearer " + tokenComun)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"nombre":"Bitacora %s","razonSocial":"Empresa","fechaInicio":"2026-01-01",\
								"fechaFin":"2026-06-30","horasPresupuestadas":500,"moneda":"BOB","periodo":"2026-1",\
								"rolCreador":"SENIOR","miembros":[]}""".formatted(UUID.randomUUID())))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long proyectoId = ((Number) JsonPath.read(proyecto, "$.id")).longValue();
		Long faseId = ((Number) JsonPath.read(
						mockMvc.perform(get("/api/v1/proyectos/" + proyectoId + "/fases")
										.header("Authorization", "Bearer " + tokenComun))
								.andReturn()
								.getResponse()
								.getContentAsString(),
						"$[0].fases[0].id"))
				.longValue();
		mockMvc.perform(post("/api/v1/fases/" + faseId + "/preparar")
						.header("Authorization", "Bearer " + tokenComun))
				.andExpect(status().isOk());

		// Sin filtro, esa acción está; con el filtro, no.
		mockMvc.perform(get("/api/v1/auditoria")
						.header("Authorization", "Bearer " + tokenAdmin)
						.param("accion", "FASE_PREPARADA")
						.param("proyectoId", proyectoId.toString()))
				.andExpect(jsonPath("$.content.length()").value(1));
		mockMvc.perform(get("/api/v1/auditoria")
						.header("Authorization", "Bearer " + tokenAdmin)
						.param("accion", "FASE_PREPARADA")
						.param("proyectoId", proyectoId.toString())
						.param("soloAdministradores", "true"))
				.andExpect(jsonPath("$.content.length()").value(0));

		// Se le da el rol de administración: la MISMA acción pasa a entrar en el filtro, porque mira el
		// rol actual y no el de entonces. Es la limitación del filtro, y queda fijada acá.
		mockMvc.perform(put("/api/v1/usuarios/" + comun.getId())
						.header("Authorization", "Bearer " + tokenAdmin)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"nombre":"Ascendido","email":"%s","rolSistema":"ADMINISTRADOR","activo":true}"""
								.formatted(comun.getEmail())))
				.andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/auditoria")
						.header("Authorization", "Bearer " + tokenAdmin)
						.param("accion", "FASE_PREPARADA")
						.param("proyectoId", proyectoId.toString())
						.param("soloAdministradores", "true"))
				.andExpect(jsonPath("$.content.length()").value(1));
	}

	@Test
	void laBitacoraEsSoloParaAdministradores() throws Exception {
		String tokenComun = token(crearUsuario(RolSistema.USUARIO).getEmail());

		mockMvc.perform(get("/api/v1/auditoria").header("Authorization", "Bearer " + tokenComun))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/v1/auditoria/acciones").header("Authorization", "Bearer " + tokenComun))
				.andExpect(status().isForbidden());
	}
}
