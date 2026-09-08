package bo.edu.ucb.saducb.modules.diccionario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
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
class DiccionarioControllerTest {

	private static final String PASSWORD = "clave12345";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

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

	// Un usuario SUPERADMIN puede subir un documento real (categoria=DOCUMENTO); se puede descargar
	// despues byte a byte igual al original.
	@Test
	void subirDocumentoYDescargarlo() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.SUPERADMIN);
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
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.SUPERADMIN);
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
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.SUPERADMIN);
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
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.SUPERADMIN);
		mockMvc.perform(multipart("/api/v1/diccionario").header("Authorization", "Bearer " + tokenAdmin))
				.andExpect(status().isBadRequest());
	}

	// categoria con un valor que no existe en el enum — antes MethodArgumentTypeMismatchException caía
	// en el catch-all y daba 500 en vez de 400.
	@Test
	void subirConCategoriaInvalidaDevuelve400() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.SUPERADMIN);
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
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.SUPERADMIN);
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
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.SUPERADMIN);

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
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.SUPERADMIN);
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
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.SUPERADMIN);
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
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.SUPERADMIN);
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

	// Un usuario normal (no SUPERADMIN) puede leer el diccionario libremente, pero no puede subir ni borrar.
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

	// Borrar un DOCUMENTO real (SUPERADMIN) lo saca del listado y del storage.
	@Test
	void eliminarDocumento() throws Exception {
		String tokenAdmin = crearUsuarioYObtenerToken(RolSistema.SUPERADMIN);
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
}
