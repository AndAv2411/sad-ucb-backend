package bo.edu.ucb.saducb.modules.diccionario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.modules.diccionario.entity.EstadoIndexacionIa;
import bo.edu.ucb.saducb.modules.diccionario.repository.DiccionarioDocumentoRepository;
import bo.edu.ucb.saducb.modules.diccionario.service.IndexacionesInterrumpidas;
import bo.edu.ucb.saducb.shared.ia.ServicioIaFalso;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Base de conocimiento de la IA contra un servicio de IA falso: un servidor HTTP del JDK dentro del test.
 * Ejercita el cliente HTTP real —el multipart, la lectura de la respuesta, la traducción de errores y el
 * timeout—, no un mock. El caso sin servicio configurado está en DiccionarioControllerTest, que corre sin URL
 * de IA.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class DiccionarioIaControllerTest {

	private static final String PASSWORD = "clave12345";

	private static final ServicioIaFalso IA = ServicioIaFalso.iniciar();

	@DynamicPropertySource
	static void apuntarAlServicioFalso(DynamicPropertyRegistry registro) {
		registro.add("sad-ucb.ia.url", IA::url);
		// Corto para que el test del timeout no tarde; ninguna otra respuesta del servicio falso se demora.
		registro.add("sad-ucb.ia.timeout-respuesta", () -> "2s");
	}

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private DiccionarioDocumentoRepository diccionarioDocumentoRepository;

	@Autowired
	private IndexacionesInterrumpidas indexacionesInterrumpidas;

	private String token;

	@BeforeEach
	void preparar() throws Exception {
		IA.reiniciar();
		token = crearAdministradorYObtenerToken();
	}

	@AfterAll
	static void detenerServicioFalso() {
		IA.detener();
	}

	// El archivo llega al servicio como multipart —con su nombre, su tipo y su contenido— en la ruta del
	// documento, y el conteo que devuelve queda guardado y visible en el listado.
	@Test
	void incorporarEnviaElArchivoYGuardaLosFragmentos() throws Exception {
		Long id = subirDocumento("nia315.pdf", "application/pdf", "texto de la NIA 315");
		IA.responder(200, "{\"fragmentos\": 42}");

		incorporar(id)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estadoIa").value("INDEXADO"))
				.andExpect(jsonPath("$.fragmentosIa").value(42));

		List<ServicioIaFalso.Peticion> peticiones = IA.peticiones();
		assertThat(peticiones).hasSize(1);
		ServicioIaFalso.Peticion peticion = peticiones.getFirst();
		assertThat(peticion.metodo()).isEqualTo("POST");
		assertThat(peticion.ruta()).isEqualTo("/ia/documentos/" + id);
		assertThat(peticion.tipoContenido()).startsWith("multipart/form-data");
		assertThat(new String(peticion.cuerpo(), StandardCharsets.UTF_8))
				.contains("name=\"archivo\"", "nia315.pdf", "application/pdf", "texto de la NIA 315")
				// El nombre del diccionario: la IA lo cita cuando el documento no es una norma (2026-10-08).
				.contains("name=\"titulo\"", campoEnListado(id, "nombre").toString());

		assertThat(campoEnListado(id, "estadoIa")).isEqualTo("INDEXADO");
		assertThat(campoEnListado(id, "fragmentosIa")).isEqualTo(42);
	}

	// El estado de la base sale del propio servicio de IA (2026-10-08): es el que la usa. Solo el administrador.
	@Test
	void elEstadoDeLaBaseLoInformaElServicioDeIa() throws Exception {
		IA.responder(200, """
				{"documentos": 4, "fragmentos": 760, "desactualizados": 12,
				 "modelo_embeddings": "sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2"}""");
		mockMvc.perform(get("/api/v1/diccionario/ia/base").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.documentos").value(4))
				.andExpect(jsonPath("$.fragmentos").value(760))
				.andExpect(jsonPath("$.desactualizados").value(12))
				.andExpect(jsonPath("$.modeloEmbeddings").value("sentence-transformers/paraphrase-multilingual-MiniLM-L12-v2"));
		assertThat(IA.peticiones().getFirst().ruta()).isEqualTo("/ia/base");

		IA.responder(500, "{}");
		mockMvc.perform(get("/api/v1/diccionario/ia/base").header("Authorization", "Bearer " + token))
				.andExpect(status().isServiceUnavailable());
	}

	// Una incorporación que quedó a medias porque el backend se detuvo pasa a ERROR al arrancar, con el conteo anterior.
	@Test
	void unaIndexacionInterrumpidaQuedaEnErrorConSuConteoAnterior() throws Exception {
		Long id = subirDocumento("nia700.pdf", "application/pdf", "texto");
		diccionarioDocumentoRepository.actualizarEstadoIa(id, EstadoIndexacionIa.INDEXANDO, 15);
		indexacionesInterrumpidas.marcar();
		assertThat(campoEnListado(id, "estadoIa")).isEqualTo("ERROR");
		assertThat(campoEnListado(id, "fragmentosIa")).isEqualTo(15);
	}

	// Volver a incorporarlo lo reindexa: queda el conteo de la última indexación.
	@Test
	void reincorporarActualizaElConteo() throws Exception {
		Long id = subirDocumento("nia530.pdf", "application/pdf", "texto");
		IA.responder(200, "{\"fragmentos\": 42}");
		incorporar(id).andExpect(status().isOk());

		IA.responder(200, "{\"fragmentos\": 7}");
		incorporar(id).andExpect(status().isOk()).andExpect(jsonPath("$.fragmentosIa").value(7));

		assertThat(IA.peticiones()).hasSize(2);
	}

	// Un 500 del servicio llega al usuario como 503 y el documento queda en ERROR, sin fragmentos.
	@Test
	void errorDelServicioDevuelve503YDejaElDocumentoEnError() throws Exception {
		Long id = subirDocumento("nia240.pdf", "application/pdf", "texto");
		IA.responder(500, "{\"detail\": \"Internal Server Error\"}");

		incorporar(id)
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.title").value("Servicio de IA no disponible"));

		assertThat(campoEnListado(id, "estadoIa")).isEqualTo("ERROR");
		assertThat(campoEnListado(id, "fragmentosIa")).isNull();
	}

	// Si falla una reindexación se conserva el conteo anterior: el servicio reemplaza los fragmentos de forma
	// atómica, así que la IA sigue usando los de la indexación previa.
	@Test
	void siFallaUnaReindexacionConservaElConteoAnterior() throws Exception {
		Long id = subirDocumento("nia330.pdf", "application/pdf", "texto");
		IA.responder(200, "{\"fragmentos\": 42}");
		incorporar(id).andExpect(status().isOk());

		IA.responder(500, "");
		incorporar(id).andExpect(status().isServiceUnavailable());

		assertThat(campoEnListado(id, "estadoIa")).isEqualTo("ERROR");
		assertThat(campoEnListado(id, "fragmentosIa")).isEqualTo(42);
	}

	// Un rechazo del documento (el 422 de FastAPI) llega como 400 con el motivo que dio el servicio.
	@Test
	void documentoRechazadoDevuelve400ConElMotivoDelServicio() throws Exception {
		Long id = subirDocumento("escaneado.pdf", "application/pdf", "imagen");
		IA.responder(422, "{\"detail\": \"El PDF no tiene texto extraible; puede ser un escaneo\"}");

		incorporar(id)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Documento no procesable"))
				.andExpect(jsonPath("$.detail").value(Matchers.containsString("no tiene texto extraible")));

		assertThat(campoEnListado(id, "estadoIa")).isEqualTo("ERROR");
	}

	// Si el servicio tarda más que el tope (2 s en esta clase), se corta la espera: 503, no una petición colgada.
	@Test
	void respuestaMasLentaQueElTopeDevuelve503() throws Exception {
		Long id = subirDocumento("lento.pdf", "application/pdf", "texto");
		IA.demorar(Duration.ofSeconds(4));

		incorporar(id).andExpect(status().isServiceUnavailable());

		assertThat(campoEnListado(id, "estadoIa")).isEqualTo("ERROR");
	}

	// Retirarlo pide al servicio que borre sus fragmentos y deja el documento fuera de la base.
	@Test
	void retirarBorraLosFragmentosYLimpiaElEstado() throws Exception {
		Long id = subirDocumento("nia500.pdf", "application/pdf", "texto");
		IA.responder(200, "{\"fragmentos\": 42}");
		incorporar(id).andExpect(status().isOk());

		IA.reiniciar();
		IA.responder(200, "{\"eliminados\": 42}");
		retirar(id)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.estadoIa").doesNotExist())
				.andExpect(jsonPath("$.fragmentosIa").doesNotExist());

		assertThat(IA.peticiones()).singleElement().satisfies(peticion -> {
			assertThat(peticion.metodo()).isEqualTo("DELETE");
			assertThat(peticion.ruta()).isEqualTo("/ia/documentos/" + id);
		});
	}

	// Si el servicio no puede borrar, el documento sigue incorporado: 503 y el estado no cambia.
	@Test
	void siElServicioNoPuedeBorrarElDocumentoSigueIncorporado() throws Exception {
		Long id = subirDocumento("nia320.pdf", "application/pdf", "texto");
		IA.responder(200, "{\"fragmentos\": 12}");
		incorporar(id).andExpect(status().isOk());

		IA.responder(503, "");
		retirar(id).andExpect(status().isServiceUnavailable());

		assertThat(campoEnListado(id, "estadoIa")).isEqualTo("INDEXADO");
		assertThat(campoEnListado(id, "fragmentosIa")).isEqualTo(12);
	}

	// Un documento que nunca se incorporó se retira sin llamar al servicio de IA.
	@Test
	void retirarUnDocumentoNoIncorporadoNoLlamaAlServicio() throws Exception {
		Long id = subirDocumento("guia.pdf", "application/pdf", "texto");

		retirar(id).andExpect(status().isOk());

		assertThat(IA.peticiones()).isEmpty();
	}

	private ResultActions incorporar(Long id) throws Exception {
		return mockMvc.perform(post("/api/v1/diccionario/" + id + "/ia").header("Authorization", "Bearer " + token));
	}

	private ResultActions retirar(Long id) throws Exception {
		return mockMvc.perform(delete("/api/v1/diccionario/" + id + "/ia").header("Authorization", "Bearer " + token));
	}

	private Long subirDocumento(String nombreArchivo, String tipoMime, String contenido) throws Exception {
		MockMultipartFile archivo =
				new MockMultipartFile("archivo", nombreArchivo, tipoMime, contenido.getBytes(StandardCharsets.UTF_8));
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

	/** Un campo de un documento, buscado por id en el listado: la tabla es global y otros tests dejan datos. */
	private Object campoEnListado(Long id, String campo) throws Exception {
		String listado = mockMvc.perform(get("/api/v1/diccionario").header("Authorization", "Bearer " + token))
				.andExpect(status().isOk())
				.andReturn()
				.getResponse()
				.getContentAsString();
		List<Object> valores = JsonPath.read(listado, "$[?(@.id == " + id + ")]." + campo);
		assertThat(valores).hasSize(1);
		return valores.getFirst();
	}

	private String crearAdministradorYObtenerToken() throws Exception {
		String email = "test-" + UUID.randomUUID() + "@ucb.edu.bo";
		Usuario usuario = new Usuario();
		usuario.setNombre("Administrador Base IA");
		usuario.setEmail(email);
		usuario.setPasswordHash(passwordEncoder.encode(PASSWORD));
		usuario.setRolSistema(RolSistema.ADMINISTRADOR);
		usuario.setActivo(true);
		usuarioRepository.save(usuario);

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
}
