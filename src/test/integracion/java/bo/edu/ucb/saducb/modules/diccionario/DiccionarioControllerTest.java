package bo.edu.ucb.saducb.modules.diccionario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class DiccionarioControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	private String crearUsuarioYObtenerToken(RolSistema rol) throws Exception {
		String email = "test-" + UUID.randomUUID() + "@ucb.edu.bo";
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Diccionario " + rol);
		usuario.setEmail(email);
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(rol);
		usuario.setActivo(true);
		usuarioRepository.save(usuario);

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

	// Un usuario ADMINISTRADOR puede subir un documento real (categoria=DOCUMENTO); se puede descargar
	// despues byte a byte igual al original.
	@Test
	void subirDocumentoYDescargarlo() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		byte[] contenido = "contenido de la plantilla".getBytes(StandardCharsets.UTF_8);
		MockMultipartFile archivo = new MockMultipartFile("archivo", "plantilla.pdf", "application/pdf", contenido);

		String subida = mockMvc.perform(multipart("/api/v1/diccionario")
						.file(archivo)
						.param("categoria", "DOCUMENTO")
						.param("nombre", "Plantilla del MPA")
						.param("descripcion", "Plantilla base para el borrador")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.categoria").value("DOCUMENTO"))
				.andExpect(jsonPath("$.url").value(org.hamcrest.Matchers.endsWith("/download")))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long id = ((Number) JsonPath.read(subida, "$.id")).longValue();

		byte[] descargado = mockMvc.perform(get("/api/v1/diccionario/" + id + "/download").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
						.string("Content-Disposition", "attachment; filename=\"Plantilla del MPA.pdf\""))
				.andReturn()
				.getResponse()
				.getContentAsByteArray();
		assertThat(new String(descargado, StandardCharsets.UTF_8)).isEqualTo("contenido de la plantilla");
	}

	// El Content-Disposition arma el nombre de descarga con la extensión del archivo original, no la
	// del nombre visible del registro (que aquí ni siquiera tiene punto) — antes bajaba sin extensión.
	@Test
	void descargaIncluyeLaExtensionDelArchivoOriginal() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		MockMultipartFile archivo = new MockMultipartFile("archivo", "original.xlsx",
				"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "x".getBytes());

		String subida = mockMvc.perform(multipart("/api/v1/diccionario")
						.file(archivo)
						.param("categoria", "DOCUMENTO")
						.param("nombre", "Plantilla de muestreo sin extension en el nombre")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long id = ((Number) JsonPath.read(subida, "$.id")).longValue();

		mockMvc.perform(get("/api/v1/diccionario/" + id + "/download").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
						.string("Content-Disposition", "attachment; filename=\"Plantilla de muestreo sin extension en el nombre.xlsx\""));
	}

	// Sin Content-Type multipart (JSON en su lugar) el endpoint no puede ni empezar a leer el request —
	// antes caía en el catch-all genérico y devolvía 500 (HttpMediaTypeNotSupportedException sin manejar).
	@Test
	void subirSinCuerpoMultipartDevuelve400() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		mockMvc.perform(post("/api/v1/diccionario")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"categoria":"DOCUMENTO","nombre":"x"}""")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isBadRequest());
	}

	// Multipart real pero sin ningún campo — faltan los @RequestParam requeridos (categoria, nombre).
	// Antes MissingServletRequestParameterException caía en el catch-all y daba 500.
	@Test
	void subirMultipartSinCamposRequeridosDevuelve400() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		mockMvc.perform(multipart("/api/v1/diccionario").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isBadRequest());
	}

	// categoria con un valor que no existe en el enum — antes MethodArgumentTypeMismatchException caía
	// en el catch-all y daba 500 en vez de 400.
	@Test
	void subirConCategoriaInvalidaDevuelve400() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		mockMvc.perform(multipart("/api/v1/diccionario")
						.param("categoria", "NO_EXISTE")
						.param("nombre", "x")
						.param("url", "https://youtube.com/watch?v=1")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isBadRequest());
	}

	// La descarga usa el MIME real guardado al subir, no uno adivinado por la extensión del nombre:
	// se sube "plantilla.docx" con contentType application/pdf (nombre y contenido real no coinciden
	// a propósito) y el Content-Type de la descarga debe ser el real (application/pdf), no el que
	// adivinaría la tabla de fallback por extensión (el de .docx).
	@Test
	void descargaUsaElMimeRealNoElAdivinadoPorExtension() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		MockMultipartFile archivo = new MockMultipartFile("archivo", "plantilla.docx", "application/pdf", "x".getBytes());

		String subida = mockMvc.perform(multipart("/api/v1/diccionario")
						.file(archivo)
						.param("categoria", "DOCUMENTO")
						.param("nombre", "Plantilla con extension enganosa")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long id = ((Number) JsonPath.read(subida, "$.id")).longValue();

		mockMvc.perform(get("/api/v1/diccionario/" + id + "/download").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().contentType("application/pdf"));
	}

	// categoria=VIDEO no sube ningun archivo — url_storage guarda el enlace externo tal cual.
	@Test
	void subirVideoConUrlExterna() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);

		mockMvc.perform(multipart("/api/v1/diccionario")
						.param("categoria", "VIDEO")
						.param("nombre", "Como llenar el cuestionario de CI")
						.param("url", "https://youtube.com/watch?v=abc123")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.categoria").value("VIDEO"))
				.andExpect(jsonPath("$.url").value("https://youtube.com/watch?v=abc123"));
	}

	// Descargar un VIDEO no tiene sentido (no hay archivo guardado) — 400, el frontend usa la url del listado.
	@Test
	void descargarVideoRechaza400() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		String subida = mockMvc.perform(multipart("/api/v1/diccionario")
						.param("categoria", "VIDEO")
						.param("nombre", "Video")
						.param("url", "https://youtube.com/watch?v=xyz")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long id = ((Number) JsonPath.read(subida, "$.id")).longValue();

		mockMvc.perform(get("/api/v1/diccionario/" + id + "/download").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isBadRequest());
	}

	// VIDEO exige url y rechaza si ademas viene un archivo adjunto — evita el ambiguo "subiste los dos".
	@Test
	void videoConArchivoAdjuntoRechaza400() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		MockMultipartFile archivo = new MockMultipartFile("archivo", "video.mp4", "video/mp4", "x".getBytes());

		mockMvc.perform(multipart("/api/v1/diccionario")
						.file(archivo)
						.param("categoria", "VIDEO")
						.param("nombre", "Video")
						.param("url", "https://youtube.com/watch?v=xyz")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isBadRequest());
	}

	// El listado se puede filtrar por categoria — solo trae los documentos, no los videos.
	@Test
	void listarFiltraPorCategoria() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		MockMultipartFile archivo = new MockMultipartFile("archivo", "norma.pdf", "application/pdf", "x".getBytes());
		String nombreDocumentoUnico = "NIA 315 " + UUID.randomUUID();
		mockMvc.perform(multipart("/api/v1/diccionario")
				.file(archivo)
				.param("categoria", "DOCUMENTO")
				.param("nombre", nombreDocumentoUnico)
				.header("Authorization", "Bearer " + tokenAdmin));
		String nombreVideoUnico = "Tutorial " + UUID.randomUUID();
		mockMvc.perform(multipart("/api/v1/diccionario")
				.param("categoria", "VIDEO")
				.param("nombre", nombreVideoUnico)
				.param("url", "https://youtube.com/watch?v=1")
				.header("Authorization", "Bearer " + tokenAdmin));

		// La tabla es global (sin scope de proyecto/fase), así que otros tests de esta clase pueden haber
		// dejado datos previos — se verifica presencia/ausencia por nombre único, no por conteo total.
		String body = mockMvc.perform(get("/api/v1/diccionario").param("categoria", "VIDEO").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		assertThat(body).contains(nombreVideoUnico);
		assertThat(body).doesNotContain(nombreDocumentoUnico);
	}

	// Un usuario normal (no ADMINISTRADOR) puede leer el diccionario libremente, pero no puede subir ni borrar.
	@Test
	void usuarioNormalPuedeLeerPeroNoSubirNiBorrar() throws Exception {
		String tokenUsuario = crearUsuarioYObtenerToken(RolSistema.USUARIO);

		mockMvc.perform(get("/api/v1/diccionario").header("Authorization", "Bearer " + tokenUsuario))
				.andExpect(status().isOk());

		mockMvc.perform(multipart("/api/v1/diccionario")
						.param("categoria", "VIDEO")
						.param("nombre", "x")
						.param("url", "https://youtube.com/watch?v=1")
						.header("Authorization", "Bearer " + tokenUsuario))
				.andExpect(status().isForbidden());

		mockMvc.perform(delete("/api/v1/diccionario/999999").header("Authorization", "Bearer " + tokenUsuario))
				.andExpect(status().isForbidden());
	}

	// Borrar un DOCUMENTO real (ADMINISTRADOR) lo saca del listado y del storage.
	@Test
	void eliminarDocumento() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		MockMultipartFile archivo = new MockMultipartFile("archivo", "borrar.pdf", "application/pdf", "x".getBytes());
		String subida = mockMvc.perform(multipart("/api/v1/diccionario")
						.file(archivo)
						.param("categoria", "DOCUMENTO")
						.param("nombre", "A borrar")
						.header("Authorization", "Bearer " + tokenAdmin))
				.andReturn()
				.getResponse()
				.getContentAsString();
		Long id = ((Number) JsonPath.read(subida, "$.id")).longValue();

		mockMvc.perform(delete("/api/v1/diccionario/" + id).header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/v1/diccionario/" + id + "/download").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isNotFound());
	}

	// Sin sad-ucb.ia.url —el caso de esta clase, y el de desarrollo hasta que exista el servicio de IA—
	// incorporar responde 503 y el documento queda en ERROR. Retirarlo después no necesita a la IA: una primera
	// indexación fallida no deja fragmentos.
	@Test
	void sinServicioDeIaIncorporarDevuelve503YElErrorSePuedeRetirar() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		Long id = subirDocumento(tokenAdmin, "nia530.pdf", "application/pdf");

		mockMvc.perform(post("/api/v1/diccionario/" + id + "/ia").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.title").value("Servicio de IA no disponible"));
		assertThat(campoEnListado(tokenAdmin, id, "estadoIa")).isEqualTo("ERROR");

		mockMvc.perform(delete("/api/v1/diccionario/" + id + "/ia").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estadoIa").doesNotExist());
		assertThat(campoEnListado(tokenAdmin, id, "estadoIa")).isNull();
	}

	// Solo PDF y Word .docx entran a la base de la IA: el listado lo anticipa con admiteIa, y un Excel o un video
	// se rechazan con 400 antes de llamar al servicio (sin servicio configurado, llamarlo daría 503).
	// V60 (pedido del autor, 2026-10-09): cada documento se puede limitar a algunos usos de la IA. Vacío = en todos,
	// también los que se agreguen; por eso elegir todos los del catálogo se guarda como vacío.
	@Test
	void losUsosDeLaIaSeLimitanSeNormalizanYSoloLosCambiaElAdministrador() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		String tokenUsuario = crearUsuarioYObtenerToken(RolSistema.USUARIO);
		Long guia = subirDocumento(tokenAdmin, "guia-asuntos.pdf", "application/pdf");

		mockMvc.perform(get("/api/v1/diccionario/ia/usos").header("Authorization", "Bearer " + tokenUsuario))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(4))
				.andExpect(jsonPath("$[0].codigo").value("RIESGOS"))
				.andExpect(jsonPath("$[2].etiqueta").value("Asuntos clave (5.1)"))
				.andExpect(jsonPath("$[3].etiqueta").value("Cuestionario de control interno (3.1)"));
		assertThat(campoEnListado(tokenAdmin, guia, "usosIa")).isEqualTo(List.of());

		String ruta = "/api/v1/diccionario/" + guia + "/ia/usos";
		mockMvc.perform(put(ruta).header("Authorization", "Bearer " + tokenAdmin)
						.contentType(MediaType.APPLICATION_JSON).content("{\"usos\":[\"ASUNTOS_CLAVE\",\"ASUNTOS_CLAVE\"]}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.usosIa.length()").value(1))
				.andExpect(jsonPath("$.usosIa[0]").value("ASUNTOS_CLAVE"));
		assertThat(campoEnListado(tokenUsuario, guia, "usosIa")).isEqualTo(List.of("ASUNTOS_CLAVE"));
		// En el orden del catálogo, no en el de la petición.
		mockMvc.perform(put(ruta).header("Authorization", "Bearer " + tokenAdmin)
						.contentType(MediaType.APPLICATION_JSON).content("{\"usos\":[\"PROCEDIMIENTOS\",\"RIESGOS\"]}"))
				.andExpect(jsonPath("$.usosIa[0]").value("RIESGOS"))
				.andExpect(jsonPath("$.usosIa[1]").value("PROCEDIMIENTOS"));
		mockMvc.perform(put(ruta).header("Authorization", "Bearer " + tokenAdmin)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"usos\":[\"RIESGOS\",\"PROCEDIMIENTOS\",\"ASUNTOS_CLAVE\",\"PREGUNTAS_CONTROL\"]}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.usosIa.length()").value(0));
		mockMvc.perform(put(ruta).header("Authorization", "Bearer " + tokenAdmin)
						.contentType(MediaType.APPLICATION_JSON).content("{\"usos\":[\"EJECUCION\"]}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("EJECUCION")));
		mockMvc.perform(put(ruta).header("Authorization", "Bearer " + tokenUsuario)
						.contentType(MediaType.APPLICATION_JSON).content("{\"usos\":[]}"))
				.andExpect(status().isForbidden());
	}

	@Test
	void soloPdfYWordSePuedenIncorporarALaIa() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		Long pdf = subirDocumento(tokenAdmin, "norma.pdf", "application/pdf");
		Long word = subirDocumento(tokenAdmin, "guia.docx",
				"application/vnd.openxmlformats-officedocument.wordprocessingml.document");
		Long excel = subirDocumento(tokenAdmin, "plantilla.xlsx",
				"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
		Long video = subirVideo(tokenAdmin);

		assertThat(campoEnListado(tokenAdmin, pdf, "admiteIa")).isEqualTo(true);
		assertThat(campoEnListado(tokenAdmin, word, "admiteIa")).isEqualTo(true);
		assertThat(campoEnListado(tokenAdmin, excel, "admiteIa")).isEqualTo(false);
		assertThat(campoEnListado(tokenAdmin, video, "admiteIa")).isEqualTo(false);

		mockMvc.perform(post("/api/v1/diccionario/" + excel + "/ia").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isBadRequest());
		mockMvc.perform(post("/api/v1/diccionario/" + video + "/ia").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isBadRequest());
		assertThat(campoEnListado(tokenAdmin, excel, "estadoIa")).isNull();
	}

	@Test
	void usuarioNormalNoPuedeGestionarLaBaseDeLaIa() throws Exception {
		String tokenUsuario = crearUsuarioYObtenerToken(RolSistema.USUARIO);

		mockMvc.perform(post("/api/v1/diccionario/999999/ia").header("Authorization", "Bearer " + tokenUsuario))
				.andExpect(status().isForbidden());
		mockMvc.perform(delete("/api/v1/diccionario/999999/ia").header("Authorization", "Bearer " + tokenUsuario))
				.andExpect(status().isForbidden());
	}

	// Eliminar un documento del diccionario borra sus fragmentos de la base de la IA (ON DELETE CASCADE de V17),
	// aunque el servicio de IA no esté. Los fragmentos se insertan a mano, como lo haría ese servicio.
	@Test
	void eliminarUnDocumentoBorraSusFragmentosDeLaIa() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		Long id = subirDocumento(tokenAdmin, "nia315.pdf", "application/pdf");
		for (int i = 1; i <= 3; i++) {
			jdbcTemplate.update(
					"INSERT INTO nia_fragmento (titulo, contenido, nia_referencia, documento_id) VALUES (?, ?, ?, ?)",
					"NIA 315, fragmento " + i, "texto del fragmento " + i, "NIA 315", id);
		}

		mockMvc.perform(delete("/api/v1/diccionario/" + id).header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isNoContent());

		Integer restantes = jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM nia_fragmento WHERE documento_id = ?", Integer.class, id);
		assertThat(restantes).isZero();
	}

	// ---- Edición y descripción (2026-09-28) ----

	private org.springframework.test.web.servlet.ResultActions editar(String token, Long id, String json)
			throws Exception {
		return mockMvc.perform(put("/api/v1/diccionario/" + id)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json)
				.header("Authorization", "Bearer " + token));
	}

	@Test
	void elAltaAceptaUnaDescripcionDeTextoLibre() throws Exception {
		String token = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);

		mockMvc.perform(multipart("/api/v1/diccionario")
						.file(new MockMultipartFile("archivo", "nia.pdf", "application/pdf", "x".getBytes()))
						.param("categoria", "DOCUMENTO")
						.param("nombre", "NIA 315")
						.param("descripcion", "Normativa")
						.param("detalle", "Identificación de riesgos. Se usa en la sub-fase 4.3.")
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.descripcion").value("Normativa"))
				.andExpect(jsonPath("$.detalle").value("Identificación de riesgos. Se usa en la sub-fase 4.3."));
	}

	@Test
	void editarCambiaNombreSeccionYDescripcion() throws Exception {
		String token = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		Long id = subirDocumento(token, "nia.pdf", "application/pdf");

		editar(token, id, """
				{"nombre": "NIA 315 Revisada", "descripcion": "Normativa", "detalle": "Versión 2019."}
				""")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nombre").value("NIA 315 Revisada"))
				.andExpect(jsonPath("$.descripcion").value("Normativa"))
				.andExpect(jsonPath("$.detalle").value("Versión 2019."));

		assertThat(campoEnListado(token, id, "detalle")).isEqualTo("Versión 2019.");
	}

	/** Reemplazo completo: lo que llega vacío queda vacío, igual que en el resto de los formularios. */
	@Test
	void editarConLaDescripcionVaciaLaBorra() throws Exception {
		String token = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		Long id = subirDocumento(token, "nia.pdf", "application/pdf");
		editar(token, id, "{\"nombre\": \"X\", \"detalle\": \"algo\"}").andExpect(status().isOk());

		editar(token, id, "{\"nombre\": \"X\", \"detalle\": \"   \"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.detalle").doesNotExist());
	}

	/**
	 * Lo que justifica que la edición no toque el archivo: un documento indexado tiene que seguir indexado. El
	 * servicio de IA fragmenta el archivo, no el nombre ni la descripción, así que editarlos no invalida nada.
	 */
	@Test
	void editarNoTocaElEstadoEnLaBaseDeLaIa() throws Exception {
		String token = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		Long id = subirDocumento(token, "nia.pdf", "application/pdf");
		jdbcTemplate.update(
				"UPDATE diccionario_documento SET estado_ia = 'INDEXADO', fragmentos_ia = 12 WHERE id = ?", id);

		editar(token, id, "{\"nombre\": \"Renombrado\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estadoIa").value("INDEXADO"))
				.andExpect(jsonPath("$.fragmentosIa").value(12));
	}

	@Test
	void editarUnVideoCambiaSuEnlace() throws Exception {
		String token = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		Long id = subirVideo(token);

		editar(token, id, "{\"nombre\": \"Video\", \"url\": \"https://youtube.com/watch?v=nuevo\"}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.url").value("https://youtube.com/watch?v=nuevo"));
	}

	@Test
	void editarUnVideoSinEnlaceRechaza400() throws Exception {
		String token = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		Long id = subirVideo(token);

		editar(token, id, "{\"nombre\": \"Video\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("url")));
	}

	/** El archivo no se reemplaza editando: se dice cómo hacerlo, en vez de ignorar el enlace en silencio. */
	@Test
	void unDocumentoNoAceptaEnlaceYDiceComoCambiarElArchivo() throws Exception {
		String token = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		Long id = subirDocumento(token, "nia.pdf", "application/pdf");

		editar(token, id, "{\"nombre\": \"X\", \"url\": \"https://otro.com/archivo.pdf\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("elimínalo y agrégalo de nuevo")));
	}

	/**
	 * Un {@code javascript:} usado como enlace ejecuta código en el navegador de quien lo abre. El frontend ya
	 * lo impedía, pero el backend lo aceptaba: ahora tampoco, ni al agregar ni al editar.
	 */
	@Test
	void unEnlaceQueNoEsHttpSeRechazaAlAgregarYAlEditar() throws Exception {
		String token = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);

		mockMvc.perform(multipart("/api/v1/diccionario")
						.param("categoria", "VIDEO")
						.param("nombre", "Malicioso")
						.param("url", "javascript:alert(1)")
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("http")));

		Long id = subirVideo(token);
		editar(token, id, "{\"nombre\": \"Video\", \"url\": \"javascript:alert(1)\"}")
				.andExpect(status().isBadRequest());
	}

	/**
	 * Pasarse del largo es un 400 que nombra el campo, no un 500. Antes del 2026-09-28 el alta no validaba el
	 * nombre y uno de más de 200 caracteres llegaba a la base y reventaba.
	 */
	@Test
	void pasarseDelLargoEs400EnLasDosPuertas() throws Exception {
		String token = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);

		mockMvc.perform(multipart("/api/v1/diccionario")
						.file(new MockMultipartFile("archivo", "a.pdf", "application/pdf", "x".getBytes()))
						.param("categoria", "DOCUMENTO")
						.param("nombre", "n".repeat(201))
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("nombre")));

		mockMvc.perform(multipart("/api/v1/diccionario")
						.file(new MockMultipartFile("archivo", "a.pdf", "application/pdf", "x".getBytes()))
						.param("categoria", "DOCUMENTO")
						.param("nombre", "Largo")
						.param("detalle", "d".repeat(5001))
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("detalle")));

		Long id = subirDocumento(token, "a.pdf", "application/pdf");
		editar(token, id, "{\"nombre\": \"" + "n".repeat(201) + "\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("nombre")));
		editar(token, id, "{\"nombre\": \"X\", \"descripcion\": \"" + "s".repeat(81) + "\"}")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("descripcion")));
	}

	@Test
	void editarSinNombreRechaza400() throws Exception {
		String token = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		Long id = subirDocumento(token, "a.pdf", "application/pdf");

		editar(token, id, "{\"nombre\": \"  \"}").andExpect(status().isBadRequest());
	}

	@Test
	void unUsuarioNormalNoPuedeEditar() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);
		String tokenUsuario = crearUsuarioYObtenerToken(RolSistema.USUARIO);
		Long id = subirDocumento(tokenAdmin, "a.pdf", "application/pdf");

		editar(tokenUsuario, id, "{\"nombre\": \"Intento\"}").andExpect(status().isForbidden());
	}

	@Test
	void editarUnaEntradaQueNoExisteDevuelve404() throws Exception {
		String token = crearUsuarioYObtenerToken(RolSistema.ADMINISTRADOR);

		editar(token, 999_999L, "{\"nombre\": \"X\"}").andExpect(status().isNotFound());
	}

	private Long subirDocumento(String token, String nombreArchivo, String tipoMime) throws Exception {
		MockMultipartFile archivo = new MockMultipartFile("archivo", nombreArchivo, tipoMime, "x".getBytes());
		String subida = mockMvc.perform(multipart("/api/v1/diccionario")
						.file(archivo)
						.param("categoria", "DOCUMENTO")
						.param("nombre", "Documento " + UUID.randomUUID())
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return ((Number) JsonPath.read(subida, "$.id")).longValue();
	}

	private Long subirVideo(String token) throws Exception {
		String subida = mockMvc.perform(multipart("/api/v1/diccionario")
						.param("categoria", "VIDEO")
						.param("nombre", "Video " + UUID.randomUUID())
						.param("url", "https://youtube.com/watch?v=abc")
						.header("Authorization", "Bearer " + token))
				.andExpect(status().isCreated())
				.andReturn()
				.getResponse()
				.getContentAsString();
		return ((Number) JsonPath.read(subida, "$.id")).longValue();
	}

	/** Un campo de un documento, buscado por id en el listado: la tabla es global y otros tests dejan datos. */
	private Object campoEnListado(String token, Long id, String campo) throws Exception {
		String listado = mockMvc.perform(get("/api/v1/diccionario").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		List<Object> valores = JsonPath.read(listado, "$[?(@.id == " + id + ")]." + campo);
		assertThat(valores).hasSize(1);
		return valores.getFirst();
	}
}
