package bo.edu.ucb.saducb.modules.evidencia;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.common.audit.AuditoriaLogRepository;
import bo.edu.ucb.saducb.modules.evidencia.entity.Evidencia;
import bo.edu.ucb.saducb.modules.evidencia.repository.EvidenciaRepository;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class EvidenciaControllerTest {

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
	private EvidenciaRepository evidenciaRepository;

	@Autowired
	private AuditoriaLogRepository auditoriaLogRepository;

	private Usuario crearUsuario() {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Evidencia");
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

	private record Escenario(String token, Long faseId, Long proyectoId, Long usuarioId) {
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
		return new Escenario(token, fases.get(4).getId(), proyectoId, usuario.getId()); // fase 3.1 = cuestionario_ci
	}

	// Ciclo de vida completo de un archivo: subir (multipart), aparece en el listado del proyecto, se descarga
	// byte a byte igual al original (modo local, sin GCS), y se borra (desaparece del listado y del storage).
	@Test
	void subirListarDescargarYBorrarEvidencia() throws Exception {
		Escenario e = armarEscenario();
		byte[] contenido = "contenido de prueba del cuestionario".getBytes(StandardCharsets.UTF_8);
		MockMultipartFile archivo = new MockMultipartFile("archivo", "cuestionario.pdf", "application/pdf", contenido);

		String subida = mockMvc.perform(multipart("/api/v1/evidencias")
						.file(archivo)
						.param("faseId", e.faseId().toString())
						.param("contexto", "CUESTIONARIO_CI")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.nombreArchivo").value("cuestionario.pdf"))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long evidenciaId = ((Number) JsonPath.read(subida, "$.id")).longValue();

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/evidencias").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1));

		byte[] descargado = mockMvc.perform(get("/api/v1/evidencias/" + evidenciaId + "/download").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsByteArray();
		assertThat(new String(descargado, StandardCharsets.UTF_8)).isEqualTo("contenido de prueba del cuestionario");

		mockMvc.perform(delete("/api/v1/evidencias/" + evidenciaId).header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/evidencias").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.length()").value(0));

		// Borrado lógico (2026-09-22): descargarla da 404 igual que si nunca hubiera existido...
		mockMvc.perform(get("/api/v1/evidencias/" + evidenciaId + "/download").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isNotFound());

		// ...pero la fila sigue ahí, con el rastro de quién y cuándo, y el archivo nunca se tocó en el storage.
		Evidencia borrada = evidenciaRepository.findById(evidenciaId).orElseThrow();
		assertThat(borrada.getEliminadoEn()).isNotNull();
		assertThat(borrada.getEliminadoPor()).isEqualTo(e.usuarioId());
	}

	// contexto=FLUJOGRAMA (fase 3.2) es el mismo código genérico que cuestionario_ci — se prueba
	// explícitamente porque el CHECK de la base y el enum ya lo soportaban desde el baseline, pero
	// hasta ahora ningún test lo había ejercitado con ese valor puntual.
	@Test
	void subirFlujogramaConContextoEspecifico() throws Exception {
		Escenario e = armarEscenario();
		Long faseFlujograma = faseRepository.findByProyectoIdOrderByOrden(e.proyectoId()).stream()
				.filter(f -> f.getCodigo().equals("3.2"))
				.findFirst()
				.orElseThrow()
				.getId();
		MockMultipartFile archivo = new MockMultipartFile("archivo", "flujograma.pdf", "application/pdf", "diagrama de flujo".getBytes());

		mockMvc.perform(multipart("/api/v1/evidencias")
						.file(archivo)
						.param("faseId", faseFlujograma.toString())
						.param("contexto", "FLUJOGRAMA")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.contexto").value("FLUJOGRAMA"))
				.andExpect(jsonPath("$.faseId").value(faseFlujograma));

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/evidencias?contexto=FLUJOGRAMA")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].nombreArchivo").value("flujograma.pdf"));
	}

	// Un cuestionario (3.1) y un flujograma (3.2) subidos con el mismo cicloId se pueden recuperar
	// juntos vía el filtro ?cicloId=, sin importar que tengan contextos distintos.
	@Test
	void emparejaEvidenciaDelMismoCicloEntreContextosDistintos() throws Exception {
		Escenario e = armarEscenario();
		Long faseFlujograma = faseRepository.findByProyectoIdOrderByOrden(e.proyectoId()).stream()
				.filter(f -> f.getCodigo().equals("3.2"))
				.findFirst()
				.orElseThrow()
				.getId();

		String cicloCreado = mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/ciclos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"nombre":"Compras","descripcion":"Ciclo de compras y pagos"}"""))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long cicloId = ((Number) JsonPath.read(cicloCreado, "$.id")).longValue();

		MockMultipartFile cuestionario =
				new MockMultipartFile("archivo", "cuestionario-compras.pdf", "application/pdf", "cuestionario".getBytes());
		mockMvc.perform(multipart("/api/v1/evidencias")
						.file(cuestionario)
						.param("faseId", e.faseId().toString())
						.param("contexto", "CUESTIONARIO_CI")
						.param("cicloId", cicloId.toString())
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.cicloId").value(cicloId));

		MockMultipartFile flujograma =
				new MockMultipartFile("archivo", "flujograma-compras.pdf", "application/pdf", "flujograma".getBytes());
		mockMvc.perform(multipart("/api/v1/evidencias")
						.file(flujograma)
						.param("faseId", faseFlujograma.toString())
						.param("contexto", "FLUJOGRAMA")
						.param("cicloId", cicloId.toString())
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.cicloId").value(cicloId));

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/evidencias?cicloId=" + cicloId)
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2));
	}

	// cicloId es opcional: subir sin especificarlo sigue funcionando igual que antes (evidencia.ciclo_id queda null).
	@Test
	void subirSinCicloIdSigueFuncionando() throws Exception {
		Escenario e = armarEscenario();
		MockMultipartFile archivo = new MockMultipartFile("archivo", "sin-ciclo.pdf", "application/pdf", "x".getBytes());
		mockMvc.perform(multipart("/api/v1/evidencias")
						.file(archivo)
						.param("faseId", e.faseId().toString())
						.param("contexto", "CUESTIONARIO_CI")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.cicloId").doesNotExist());
	}

	// Un tipo de archivo fuera de la whitelist configurada (ej. un .exe) rechaza con 400 antes de guardarlo.
	@Test
	void subirConMimeNoPermitidoDevuelve400() throws Exception {
		Escenario e = armarEscenario();
		MockMultipartFile archivo =
				new MockMultipartFile("archivo", "script.exe", "application/x-msdownload", "x".getBytes());
		mockMvc.perform(multipart("/api/v1/evidencias")
						.file(archivo)
						.param("faseId", e.faseId().toString())
						.param("contexto", "OTRO")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest());
	}

	// Un archivo 1 byte más grande que el máximo configurado (25MB) rechaza con 400, no con un error crudo de Spring.
	@Test
	void subirArchivoMuyGrandeDevuelve400() throws Exception {
		Escenario e = armarEscenario();
		byte[] contenidoGrande = new byte[26_214_401]; // 1 byte más que el máximo configurado (25MB)
		MockMultipartFile archivo = new MockMultipartFile("archivo", "grande.pdf", "application/pdf", contenidoGrande);
		mockMvc.perform(multipart("/api/v1/evidencias")
						.file(archivo)
						.param("faseId", e.faseId().toString())
						.param("contexto", "OTRO")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest());
	}

	// faseId es un filtro opcional más del listado por proyecto: sin él siguen viniendo todas las
	// evidencias mezcladas (compatibilidad hacia atrás, lo que hoy hace el frontend recortando en
	// memoria); con él, solo las de esa sub-fase; combinado con contexto=OTRO cubre el caso real que
	// motiva el filtro (documentos de respaldo por sub-fase, mismo contexto en las 11).
	@Test
	void filtraEvidenciasPorFaseId() throws Exception {
		Escenario e = armarEscenario();
		Long faseFlujograma = faseRepository.findByProyectoIdOrderByOrden(e.proyectoId()).stream()
				.filter(f -> f.getCodigo().equals("3.2"))
				.findFirst()
				.orElseThrow()
				.getId();

		MockMultipartFile cuestionario =
				new MockMultipartFile("archivo", "cuestionario.pdf", "application/pdf", "cuestionario".getBytes());
		mockMvc.perform(multipart("/api/v1/evidencias")
						.file(cuestionario)
						.param("faseId", e.faseId().toString())
						.param("contexto", "CUESTIONARIO_CI")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated());

		MockMultipartFile respaldo =
				new MockMultipartFile("archivo", "respaldo-3.1.pdf", "application/pdf", "respaldo".getBytes());
		mockMvc.perform(multipart("/api/v1/evidencias")
						.file(respaldo)
						.param("faseId", e.faseId().toString())
						.param("contexto", "OTRO")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated());

		MockMultipartFile flujograma =
				new MockMultipartFile("archivo", "flujograma.pdf", "application/pdf", "flujograma".getBytes());
		mockMvc.perform(multipart("/api/v1/evidencias")
						.file(flujograma)
						.param("faseId", faseFlujograma.toString())
						.param("contexto", "FLUJOGRAMA")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated());

		// sin faseId: las 3, sin cambiar el comportamiento actual
		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/evidencias").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(3));

		// solo faseId: las 2 de la sub-fase 3.1 (cuestionario + respaldo), sin el flujograma de 3.2
		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/evidencias?faseId=" + e.faseId())
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2));

		// faseId + contexto=OTRO: el caso real que motiva el cambio, solo el respaldo de 3.1
		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/evidencias?faseId=" + e.faseId() + "&contexto=OTRO")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].nombreArchivo").value("respaldo-3.1.pdf"));
	}

	// Un faseId que pertenece a otro proyecto no rompe nada ni filtra "sin querer" evidencia ajena:
	// simplemente no matchea ninguna fila de este proyecto, lista vacía en vez de error. El control de
	// acceso real es @PreAuthorize esMiembro sobre el proyecto del path, no este filtro.
	@Test
	void faseIdDeOtroProyectoDevuelveListaVacia() throws Exception {
		Escenario e = armarEscenario();
		MockMultipartFile archivo = new MockMultipartFile("archivo", "cuestionario.pdf", "application/pdf", "x".getBytes());
		mockMvc.perform(multipart("/api/v1/evidencias")
						.file(archivo)
						.param("faseId", e.faseId().toString())
						.param("contexto", "CUESTIONARIO_CI")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated());

		Escenario otro = armarEscenario();

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/evidencias?faseId=" + otro.faseId())
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(0));
	}

	// Un usuario ajeno al proyecto no puede subir evidencia a una de sus fases — 403.
	@Test
	void noMiembroRecibe403AlSubir() throws Exception {
		Escenario e = armarEscenario();
		Usuario ajeno = crearUsuario();
		MockMultipartFile archivo = new MockMultipartFile("archivo", "x.pdf", "application/pdf", "x".getBytes());
		mockMvc.perform(multipart("/api/v1/evidencias")
						.file(archivo)
						.param("faseId", e.faseId().toString())
						.param("contexto", "OTRO")
						.header("Authorization", "Bearer " + token(ajeno.getEmail())))
				.andExpect(status().isForbidden());
	}

	// Descripción opcional (V24, 2026-09-22): viaja en la subida y vuelve en la respuesta y en el listado,
	// recortada de espacios.
	@Test
	void laDescripcionSeGuardaYApareceEnElListado() throws Exception {
		Escenario e = armarEscenario();
		MockMultipartFile archivo = new MockMultipartFile("archivo", "acta.pdf", "application/pdf", "acta".getBytes());

		mockMvc.perform(multipart("/api/v1/evidencias")
						.file(archivo)
						.param("faseId", e.faseId().toString())
						.param("contexto", "OTRO")
						.param("descripcion", "  Acta de la reunión de inicio con gerencia  ")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.descripcion").value("Acta de la reunión de inicio con gerencia"));

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/evidencias").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$[0].descripcion").value("Acta de la reunión de inicio con gerencia"));
	}

	// Sin descripción, o con una en blanco, queda en null: el listado no tiene que distinguir "" de "no hay".
	@Test
	void unaDescripcionEnBlancoSeGuardaComoNull() throws Exception {
		Escenario e = armarEscenario();
		MockMultipartFile archivo = new MockMultipartFile("archivo", "acta.pdf", "application/pdf", "acta".getBytes());

		mockMvc.perform(multipart("/api/v1/evidencias")
						.file(archivo)
						.param("faseId", e.faseId().toString())
						.param("contexto", "OTRO")
						.param("descripcion", "   ")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.descripcion").value(org.hamcrest.Matchers.nullValue()));
	}

	// Borde exacto y borde más uno contra VARCHAR(500): pasarse es un 400 que nombra el campo, no el 500 del
	// insert, y no deja el archivo subido a medias.
	@Test
	void unaDescripcionDeMasDe500CaracteresDevuelve400() throws Exception {
		Escenario e = armarEscenario();
		MockMultipartFile archivo = new MockMultipartFile("archivo", "acta.pdf", "application/pdf", "acta".getBytes());

		mockMvc.perform(multipart("/api/v1/evidencias")
						.file(archivo)
						.param("faseId", e.faseId().toString())
						.param("contexto", "OTRO")
						.param("descripcion", "a".repeat(500))
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated());

		mockMvc.perform(multipart("/api/v1/evidencias")
						.file(archivo)
						.param("faseId", e.faseId().toString())
						.param("contexto", "OTRO")
						.param("descripcion", "a".repeat(501))
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Error de validación"))
				.andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.startsWith("descripcion:")));

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/evidencias").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.length()").value(1));
	}

	// --- Borrado lógico, solo el autor (2026-09-22) --------------------------------------------

	/**
	 * Otro miembro del mismo proyecto —no quien la subió— no puede borrar la evidencia: 403. Antes bastaba con
	 * ser miembro; ahora hace falta además ser el autor.
	 */
	@Test
	void otroMiembroNoPuedeBorrarUnaEvidenciaAjena() throws Exception {
		Escenario e = armarEscenario();
		MockMultipartFile archivo = new MockMultipartFile("archivo", "x.pdf", "application/pdf", "x".getBytes());
		String subida = mockMvc.perform(multipart("/api/v1/evidencias")
						.file(archivo)
						.param("faseId", e.faseId().toString())
						.param("contexto", "OTRO")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long evidenciaId = ((Number) JsonPath.read(subida, "$.id")).longValue();

		Usuario otroMiembro = crearUsuario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/miembros")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"usuarioId\":%d,\"rol\":\"SENIOR\"}".formatted(otroMiembro.getId())));

		mockMvc.perform(delete("/api/v1/evidencias/" + evidenciaId).header("Authorization", "Bearer " + token(otroMiembro.getEmail())))
				.andExpect(status().isForbidden());

		// Y sigue vigente: ni se borró ni se marcó.
		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/evidencias").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.length()").value(1));
	}

	/**
	 * Ni un revisor (GERENTE) del mismo proyecto puede borrar la evidencia de otro: la regla no tiene excepción
	 * de rol, a propósito (ver el javadoc de {@code ProyectoSecurity.esAutorDeEvidencia}).
	 */
	@Test
	void unRevisorTampocoPuedeBorrarUnaEvidenciaAjena() throws Exception {
		Escenario e = armarEscenario();
		MockMultipartFile archivo = new MockMultipartFile("archivo", "x.pdf", "application/pdf", "x".getBytes());
		String subida = mockMvc.perform(multipart("/api/v1/evidencias")
						.file(archivo)
						.param("faseId", e.faseId().toString())
						.param("contexto", "OTRO")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long evidenciaId = ((Number) JsonPath.read(subida, "$.id")).longValue();

		Usuario revisor = crearUsuario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/miembros")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"usuarioId\":%d,\"rol\":\"GERENTE\"}".formatted(revisor.getId())));

		mockMvc.perform(delete("/api/v1/evidencias/" + evidenciaId).header("Authorization", "Bearer " + token(revisor.getEmail())))
				.andExpect(status().isForbidden());
	}

	/** Un usuario ajeno al proyecto (ni miembro, ni mucho menos autor) recibe 403 al intentar borrar. */
	@Test
	void unUsuarioAjenoAlProyectoRecibe403AlBorrar() throws Exception {
		Escenario e = armarEscenario();
		MockMultipartFile archivo = new MockMultipartFile("archivo", "x.pdf", "application/pdf", "x".getBytes());
		String subida = mockMvc.perform(multipart("/api/v1/evidencias")
						.file(archivo)
						.param("faseId", e.faseId().toString())
						.param("contexto", "OTRO")
						.header("Authorization", "Bearer " + e.token()))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long evidenciaId = ((Number) JsonPath.read(subida, "$.id")).longValue();

		Usuario ajeno = crearUsuario();
		mockMvc.perform(delete("/api/v1/evidencias/" + evidenciaId).header("Authorization", "Bearer " + token(ajeno.getEmail())))
				.andExpect(status().isForbidden());
	}

	/** Borrar dos veces la misma evidencia: la primera funciona, la segunda da 404 — ya no está vigente. */
	@Test
	void borrarDosVecesLaMismaEvidenciaDa404LaSegundaVez() throws Exception {
		Escenario e = armarEscenario();
		MockMultipartFile archivo = new MockMultipartFile("archivo", "x.pdf", "application/pdf", "x".getBytes());
		String subida = mockMvc.perform(multipart("/api/v1/evidencias")
						.file(archivo)
						.param("faseId", e.faseId().toString())
						.param("contexto", "OTRO")
						.header("Authorization", "Bearer " + e.token()))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long evidenciaId = ((Number) JsonPath.read(subida, "$.id")).longValue();

		mockMvc.perform(delete("/api/v1/evidencias/" + evidenciaId).header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isNoContent());
		mockMvc.perform(delete("/api/v1/evidencias/" + evidenciaId).header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isNotFound());
	}

	/**
	 * Borrar una evidencia queda en la bitácora que ven los administradores (2026-09-22), con el
	 * proyecto completo —no {@code null}—: a diferencia de {@code PROYECTO_ELIMINADO}, acá la fila
	 * sigue existiendo cuando el aspecto se ejecuta (es borrado lógico), así que
	 * {@code EvidenciaResponse.getProyectoId()} tiene de dónde sacarlo.
	 */
	@Test
	void borrarQuedaRegistradoEnLaBitacoraConElProyecto() throws Exception {
		Escenario e = armarEscenario();
		MockMultipartFile archivo = new MockMultipartFile("archivo", "x.pdf", "application/pdf", "x".getBytes());
		String subida = mockMvc.perform(multipart("/api/v1/evidencias")
						.file(archivo)
						.param("faseId", e.faseId().toString())
						.param("contexto", "OTRO")
						.header("Authorization", "Bearer " + e.token()))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long evidenciaId = ((Number) JsonPath.read(subida, "$.id")).longValue();

		mockMvc.perform(delete("/api/v1/evidencias/" + evidenciaId).header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isNoContent());

		assertThat(auditoriaLogRepository.findByAccion("EVIDENCIA_ELIMINADA"))
				.anySatisfy(log -> {
					assertThat(log.getUsuarioId()).isEqualTo(e.usuarioId());
					assertThat(log.getProyectoId()).isEqualTo(e.proyectoId());
					// jsonb normaliza el texto al guardarlo (espacio después de ":") — mismo criterio que
					// ProyectoControllerTest para PROYECTO_ELIMINADO.
					assertThat(log.getDetalle()).contains("\"id\": " + evidenciaId);
				});
	}

}
