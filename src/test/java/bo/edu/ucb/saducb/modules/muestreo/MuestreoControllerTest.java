package bo.edu.ucb.saducb.modules.muestreo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import bo.edu.ucb.saducb.TestcontainersConfiguration;
import bo.edu.ucb.saducb.modules.fase.entity.Fase;
import bo.edu.ucb.saducb.modules.fase.repository.FaseRepository;
import bo.edu.ucb.saducb.modules.muestreo.entity.Muestreo;
import bo.edu.ucb.saducb.modules.muestreo.entity.MuestreoElemento;
import bo.edu.ucb.saducb.modules.muestreo.entity.PoblacionElemento;
import bo.edu.ucb.saducb.modules.muestreo.entity.TipoMuestreoElemento;
import bo.edu.ucb.saducb.modules.muestreo.repository.MuestreoElementoRepository;
import bo.edu.ucb.saducb.modules.muestreo.repository.MuestreoRepository;
import bo.edu.ucb.saducb.modules.muestreo.repository.PoblacionElementoRepository;
import bo.edu.ucb.saducb.modules.seguridad.entity.RolSistema;
import bo.edu.ucb.saducb.modules.seguridad.entity.Usuario;
import bo.edu.ucb.saducb.modules.seguridad.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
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
class MuestreoControllerTest {

	private static final String PASSWORD = "clave12345";
	private static final String MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UsuarioRepository usuarioRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private FaseRepository faseRepository;

	@Autowired
	private MuestreoRepository muestreoRepository;

	@Autowired
	private PoblacionElementoRepository poblacionElementoRepository;

	@Autowired
	private MuestreoElementoRepository muestreoElementoRepository;

	private Usuario crearUsuario() {
		Usuario usuario = new Usuario();
		usuario.setNombre("Usuario Muestreo");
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

	/** Crea proyecto + devuelve [token, faseId de la 4.2]. */
	private record Escenario(String token, Long faseId, Long proyectoId) {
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
		// orden 8 = codigo "4.2" (Muestreo de auditoría), índice 7 de la lista ordenada.
		return new Escenario(token, fases.get(7).getId(), proyectoId);
	}

	/**
	 * Construye un .xlsx en memoria imitando el layout real y no contiguo del Excel de BEBA: 2 filas de
	 * metadata, encabezado en la fila 3 (1-based), y columnas salteadas (número de fila en col 1, código en
	 * col 2, cliente en col 4, saldo en col 6, con columnas irrelevantes intercaladas en 0/3/5).
	 */
	private byte[] construirExcelPoblacion(List<Object[]> filas) throws IOException {
		try (XSSFWorkbook workbook = new XSSFWorkbook()) {
			Sheet sheet = workbook.createSheet("Poblacion");
			sheet.createRow(0).createCell(0).setCellValue("Empresa Demo S.A.");
			sheet.createRow(1).createCell(0).setCellValue("Al 31/12/2026");
			Row header = sheet.createRow(2);
			header.createCell(0).setCellValue("X");
			header.createCell(1).setCellValue("Nro");
			header.createCell(2).setCellValue("Codigo");
			header.createCell(3).setCellValue("Fecha");
			header.createCell(4).setCellValue("Cliente");
			header.createCell(5).setCellValue("Factura");
			header.createCell(6).setCellValue("Saldo");
			int filaIdx = 3;
			for (Object[] fila : filas) {
				Row row = sheet.createRow(filaIdx++);
				row.createCell(0).setCellValue("-");
				row.createCell(1).setCellValue((Integer) fila[0]);
				row.createCell(2).setCellValue((String) fila[1]);
				row.createCell(3).setCellValue("2026-01-01");
				row.createCell(4).setCellValue((String) fila[2]);
				row.createCell(5).setCellValue("FAC-001");
				row.createCell(6).setCellValue(((BigDecimal) fila[3]).doubleValue());
			}
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			workbook.write(out);
			return out.toByteArray();
		}
	}

	private byte[] construirExcelPoblacionConSaldoInvalido() throws IOException {
		try (XSSFWorkbook workbook = new XSSFWorkbook()) {
			Sheet sheet = workbook.createSheet("Poblacion");
			sheet.createRow(0);
			sheet.createRow(1);
			Row header = sheet.createRow(2);
			header.createCell(1).setCellValue("Nro");
			header.createCell(2).setCellValue("Codigo");
			header.createCell(4).setCellValue("Cliente");
			header.createCell(6).setCellValue("Saldo");
			Row row = sheet.createRow(3);
			row.createCell(1).setCellValue(1);
			row.createCell(2).setCellValue("C001");
			row.createCell(4).setCellValue("Cliente Uno");
			row.createCell(6).setCellValue("N/A");
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			workbook.write(out);
			return out.toByteArray();
		}
	}

	private void subirPoblacion(Escenario e, List<Object[]> filas) throws Exception {
		byte[] excel = construirExcelPoblacion(filas);
		MockMultipartFile archivo = new MockMultipartFile("archivo", "poblacion.xlsx", MIME_XLSX, excel);
		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion")
						.file(archivo)
						.param("filaHeader", "3")
						.param("colNumeroFila", "1")
						.param("colCodigo", "2")
						.param("colCliente", "4")
						.param("colSaldo", "6")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated());
	}

	// La vista previa devuelve las filas crudas (encabezado incluido) sin ningún mapeo de columnas aplicado,
	// y no persiste absolutamente nada — es solo para que el usuario elija fila de encabezado y columnas.
	@Test
	void vistaPreviaDevuelveFilasCrudasSinPersistir() throws Exception {
		Escenario e = armarEscenario();
		byte[] excel = construirExcelPoblacion(
				List.<Object[]>of(new Object[] {1, "C001", "Cliente Uno", new BigDecimal("1000.00")}));
		MockMultipartFile archivo = new MockMultipartFile("archivo", "poblacion.xlsx", MIME_XLSX, excel);

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion/vista-previa")
						.file(archivo)
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.filas[2].celdas[1]").value("Nro"))
				.andExpect(jsonPath("$.filas[2].celdas[4]").value("Cliente"))
				.andExpect(jsonPath("$.hojas.length()").value(1))
				.andExpect(jsonPath("$.hoja").value(0));

		assertThat(muestreoRepository.findByFaseId(e.faseId())).isEmpty();
	}

	// Importar con el mapeo de columnas persiste poblacion_elemento con los valores correctos (layout no
	// contiguo, como el Excel real de BEBA), calcula los totales, y guarda el Excel original como evidencia
	// con contexto=POBLACION_MUESTREO (reutilizando EvidenciaService del Sprint 4).
	@Test
	void subirPoblacionConMapeoPersisteElementosCorrectosYGuardaEvidencia() throws Exception {
		Escenario e = armarEscenario();
		byte[] excel = construirExcelPoblacion(List.of(
				new Object[] {1, "C001", "Cliente Uno", new BigDecimal("1000.00")},
				new Object[] {2, "C002", "Cliente Dos", new BigDecimal("2000.00")},
				new Object[] {3, "C003", "Cliente Tres", new BigDecimal("3000.00")}));
		MockMultipartFile archivo = new MockMultipartFile("archivo", "poblacion.xlsx", MIME_XLSX, excel);

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion")
						.file(archivo)
						.param("nombrePoblacion", "Clientes 2026")
						.param("filaHeader", "3")
						.param("colNumeroFila", "1")
						.param("colCodigo", "2")
						.param("colCliente", "4")
						.param("colSaldo", "6")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.totalRegistrosPoblacion").value(3))
				.andExpect(jsonPath("$.totalMontoPoblacion").value(6000.00))
				.andExpect(jsonPath("$.poblacionNombre").value("Clientes 2026"));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.totalElementos").value(3))
				.andExpect(jsonPath("$.elementos[0].codigo").value("C001"))
				.andExpect(jsonPath("$.elementos[0].cliente").value("Cliente Uno"));

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/evidencias?contexto=POBLACION_MUESTREO")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.length()").value(1));
	}

	// Una celda de saldo no numérica ("N/A") rechaza con 400, y el mensaje trae el número de fila del Excel
	// donde está el problema (fila 4 = primera fila de datos después del encabezado en la fila 3).
	@Test
	void subirPoblacionConSaldoNoNumericoRechaza400() throws Exception {
		Escenario e = armarEscenario();
		byte[] excel = construirExcelPoblacionConSaldoInvalido();
		MockMultipartFile archivo = new MockMultipartFile("archivo", "poblacion.xlsx", MIME_XLSX, excel);

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion")
						.file(archivo)
						.param("filaHeader", "3")
						.param("colNumeroFila", "1")
						.param("colCodigo", "2")
						.param("colCliente", "4")
						.param("colSaldo", "6")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("Fila 4")));
	}

	// Marcar partidas específicas es reemplazo completo, no aditivo: un segundo POST con un set distinto
	// deja seleccionados solo los ids de ese segundo request, no la unión con el primero.
	@Test
	void marcarPartidasEspecificasReemplazaSetCompleto() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, List.of(
				new Object[] {1, "C001", "Cliente Uno", new BigDecimal("1000.00")},
				new Object[] {2, "C002", "Cliente Dos", new BigDecimal("2000.00")},
				new Object[] {3, "C003", "Cliente Tres", new BigDecimal("3000.00")}));
		Muestreo muestreo = muestreoRepository.findByFaseId(e.faseId()).orElseThrow();
		List<PoblacionElemento> elementos = poblacionElementoRepository.findByMuestreoIdOrderByNumeroFila(muestreo.getId());
		Long id1 = elementos.get(0).getId();
		Long id2 = elementos.get(1).getId();
		Long id3 = elementos.get(2).getId();

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/muestreo/partidas-especificas")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"poblacionElementoIds\":[%d]}".formatted(id1)))
				.andExpect(status().isNoContent());

		List<PoblacionElemento> despues1 = poblacionElementoRepository.findByMuestreoIdOrderByNumeroFila(muestreo.getId());
		assertThat(despues1.stream().filter(PoblacionElemento::isSeleccionado).map(PoblacionElemento::getId).toList())
				.containsExactly(id1);

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/muestreo/partidas-especificas")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"poblacionElementoIds\":[%d,%d]}".formatted(id2, id3)))
				.andExpect(status().isNoContent());

		List<PoblacionElemento> despues2 = poblacionElementoRepository.findByMuestreoIdOrderByNumeroFila(muestreo.getId());
		assertThat(despues2.stream().filter(PoblacionElemento::isSeleccionado).map(PoblacionElemento::getId).toList())
				.containsExactlyInAnyOrder(id2, id3);
	}

	// Caso determinístico completo: intervalo/tamaño verificados a mano (intervalo=500, tamaño=20), la
	// partida específica queda separada, y cada elemento del resto aparece UNA sola vez en el resultado
	// aunque su saldo cubra varias de las 20 posiciones calculadas (dedupe correcto de MUM, no un bug).
	@Test
	void ejecutarCalculaIntervaloYTamanoYDeduplicaElementosQueAbarcanVariasPosiciones() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, List.of(
				new Object[] {1, "C001", "Cliente Uno", new BigDecimal("1000.00")},
				new Object[] {2, "C002", "Cliente Dos", new BigDecimal("2000.00")},
				new Object[] {3, "C003", "Cliente Tres", new BigDecimal("3000.00")},
				new Object[] {4, "C004", "Cliente Cuatro", new BigDecimal("4000.00")},
				new Object[] {5, "C005", "Cliente Cinco especifica", new BigDecimal("5000.00")}));
		Muestreo muestreo = muestreoRepository.findByFaseId(e.faseId()).orElseThrow();
		List<PoblacionElemento> elementos = poblacionElementoRepository.findByMuestreoIdOrderByNumeroFila(muestreo.getId());
		Long idEspecifica = elementos.get(4).getId();

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/muestreo/partidas-especificas")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"poblacionElementoIds\":[%d]}".formatted(idEspecifica)));

		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/muestreo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"materialidadEjecucion":1500.00,"riesgoIncorreccionMaterial":"ALTO"}"""))
				.andExpect(status().isOk());

		// Riesgo alto y sin otros procedimientos sustantivos: RAI = 5 %, factor = 3,00 (tabla del AICPA).
		// intervalo = 1500/3,00 = 500; población sujeta a muestreo = 10000 (los 4 que no son partida
		// específica); tamaño = ceil(10000/500) = 20.
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/muestreo/ejecutar")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/muestreo").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.valorPartidasEspecificas").value(5000.00))
				.andExpect(jsonPath("$.valorPoblacionSujetaAMuestreo").value(10000.00))
				.andExpect(jsonPath("$.calculo.riesgoAceptacionIncorrecta").value(0.05))
				.andExpect(jsonPath("$.calculo.factorConfiabilidad").value(3.00))
				.andExpect(jsonPath("$.calculo.intervalo").value(500.00))
				.andExpect(jsonPath("$.calculo.tamanoMuestra").value(20))
				.andExpect(jsonPath("$.ejecucion.elementosSeleccionados").value(4))
				.andExpect(jsonPath("$.ejecucion.arranqueAleatorio").isNotEmpty());

		List<MuestreoElemento> resultado = muestreoElementoRepository.findByMuestreoIdOrderByTipoDescNumeroRegistro(muestreo.getId());
		assertThat(resultado.stream().filter(x -> x.getTipo() == TipoMuestreoElemento.PARTIDA_ESPECIFICA).toList()).hasSize(1);
		// Los 4 elementos del resto (saldos 1000/2000/3000/4000, todos >= al intervalo de 500) caen seguro en
		// al menos una posición cada uno; el dedupe por elemento asegura que cada uno aparezca UNA sola vez
		// aunque su saldo cubra varias de las 20 posiciones (comportamiento correcto de MUM, no un bug).
		assertThat(resultado.stream().filter(x -> x.getTipo() == TipoMuestreoElemento.ALEATORIO).toList()).hasSize(4);
	}

	// Ejecutar sin haber completado el cuestionario (materialidad, factor de confianza, etc.) rechaza con 400
	// antes de dividir por nada.
	@Test
	void ejecutarSinConfiguracionCompletaRechaza400() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, List.<Object[]>of(new Object[] {1, "C001", "Cliente Uno", new BigDecimal("1000.00")}));
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/muestreo/ejecutar").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest());
	}

	/**
	 * Sin valorar el riesgo de incorrección material no hay factor de confiabilidad que derivar, así que no hay
	 * tamaño de muestra: ejecutar rechaza con 400 y lo dice. Antes este campo era decorativo —el cálculo salía del
	 * factor que el auditor tecleaba— y se podía ejecutar un muestreo sin haber valorado ningún riesgo.
	 */
	@Test
	void ejecutarSinValorarElRiesgoRechaza400() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, List.<Object[]>of(new Object[] {1, "C001", "Cliente Uno", new BigDecimal("1000.00")}));
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/muestreo")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"materialidadEjecucion":500.00}"""));

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/muestreo/ejecutar").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("riesgo de incorrección material")));
	}

	/**
	 * Esperar más incorrecciones de las que la materialidad de ejecución tolera no da una muestra enorme: no da
	 * ninguna. Se rechaza al GUARDAR el cuestionario, no al ejecutarlo, para que el auditor lo vea mientras tiene
	 * los dos campos delante.
	 */
	@Test
	void guardarUnaIncorreccionEsperadaQueSeComeLaMaterialidadRechaza400() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, List.<Object[]>of(new Object[] {1, "C001", "Cliente Uno", new BigDecimal("1000.00")}));

		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/muestreo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"materialidadEjecucion":1000.00,"incorreccionEsperada":700.00,"riesgoIncorreccionMaterial":"ALTO"}"""))
				.andExpect(status().isBadRequest());

		// Y no escribió nada: el cuestionario sigue vacío.
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/muestreo").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.materialidadEjecucion").doesNotExist());
	}

	/**
	 * El mismo cuestionario, con y sin otros procedimientos sustantivos: con ellos el muestreo carga con menos
	 * riesgo, el factor baja de 3,00 a 2,31 y la muestra se achica. Es la mitad del modelo de riesgo que antes se
	 * contestaba en un campo de texto libre que no entraba en ningún cálculo.
	 */
	@Test
	void otrosProcedimientosSustantivosBajanElFactorYElTamano() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, List.of(
				new Object[] {1, "C001", "Cliente Uno", new BigDecimal("6000.00")},
				new Object[] {2, "C002", "Cliente Dos", new BigDecimal("6000.00")}));

		String sinOtros = mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/muestreo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"materialidadEjecucion":1500.00,"riesgoIncorreccionMaterial":"ALTO"}"""))
				.andExpect(jsonPath("$.calculo.factorConfiabilidad").value(3.00))
				.andExpect(jsonPath("$.calculo.intervalo").value(500.00))
				.andExpect(jsonPath("$.calculo.tamanoMuestra").value(24))
				.andReturn()
				.getResponse()
				.getContentAsString();
		String version = JsonPath.read(sinOtros, "$.version");

		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/muestreo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"materialidadEjecucion":1500.00,"riesgoIncorreccionMaterial":"ALTO","otrosProcedimientosSustantivos":true,"version":"%s"}"""
								.formatted(version)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.calculo.riesgoAceptacionIncorrecta").value(0.10))
				.andExpect(jsonPath("$.calculo.factorConfiabilidad").value(2.31))
				.andExpect(jsonPath("$.calculo.tamanoMuestra").value(19));
	}

	/**
	 * Marcar partidas específicas cambia la población que se muestrea, así que invalida la muestra ya ejecutada. Sin
	 * esto, la pantalla podía mostrar una muestra vieja calculada sobre una población que ya no era esa.
	 */
	@Test
	void marcarPartidasEspecificasInvalidaLaMuestraEjecutada() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, List.of(
				new Object[] {1, "C001", "Cliente Uno", new BigDecimal("1000.00")},
				new Object[] {2, "C002", "Cliente Dos", new BigDecimal("2000.00")}));
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/muestreo")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"materialidadEjecucion":1500.00,"riesgoIncorreccionMaterial":"ALTO"}"""));
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/muestreo/ejecutar").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk());

		Muestreo muestreo = muestreoRepository.findByFaseId(e.faseId()).orElseThrow();
		Long primerId = poblacionElementoRepository.findByMuestreoIdOrderByNumeroFila(muestreo.getId()).get(0).getId();

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/muestreo/partidas-especificas")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"poblacionElementoIds\":[%d]}".formatted(primerId)))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/muestreo").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.ejecucion").doesNotExist())
				.andExpect(jsonPath("$.valorPartidasEspecificas").value(1000.00))
				.andExpect(jsonPath("$.valorPoblacionSujetaAMuestreo").value(2000.00));
		assertThat(muestreoElementoRepository.findByMuestreoIdOrderByTipoDescNumeroRegistro(muestreo.getId())).isEmpty();
	}

	// Cuestionario completo pero ninguna población importada todavía — ejecutar rechaza con 400, no divide por cero.
	@Test
	void ejecutarConPoblacionVaciaRechaza400() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/muestreo")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"materialidadEjecucion":1500.00,"riesgoIncorreccionMaterial":"ALTO"}"""));

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/muestreo/ejecutar").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest());
	}

	// Subir una población nueva invalida cualquier muestra ya ejecutada: intervalo/tamaño vuelven a null y
	// muestreo_elemento se vacía, forzando volver a correr ejecutar sobre los datos nuevos.
	@Test
	void reSubirPoblacionLimpiaMuestreoElementoYResultadoPrevios() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, List.of(
				new Object[] {1, "C001", "Cliente Uno", new BigDecimal("1000.00")},
				new Object[] {2, "C002", "Cliente Dos", new BigDecimal("2000.00")}));
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/muestreo")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"materialidadEjecucion":1500.00,"riesgoIncorreccionMaterial":"ALTO"}"""));
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/muestreo/ejecutar").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk());

		Muestreo muestreo = muestreoRepository.findByFaseId(e.faseId()).orElseThrow();
		assertThat(muestreoElementoRepository.findByMuestreoIdOrderByTipoDescNumeroRegistro(muestreo.getId())).isNotEmpty();

		subirPoblacion(e, List.<Object[]>of(new Object[] {1, "C001", "Cliente Uno Nuevo", new BigDecimal("500.00")}));

		Muestreo muestreoDespues = muestreoRepository.findByFaseId(e.faseId()).orElseThrow();
		assertThat(muestreoDespues.getArranqueAleatorio()).isNull();
		assertThat(muestreoElementoRepository.findByMuestreoIdOrderByTipoDescNumeroRegistro(muestreoDespues.getId())).isEmpty();
	}

	// confirmar exige que ejecutar ya haya corrido (muestreo_elemento no vacío) — sin eso, rechaza con 400.
	@Test
	void confirmarSinEjecutarPreviamenteRechaza400() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, List.<Object[]>of(new Object[] {1, "C001", "Cliente Uno", new BigDecimal("1000.00")}));
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/muestreo/confirmar").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest());
	}

	// Decisión confirmada del usuario: confirmar es solo validación, nunca toca fase.estado — a diferencia
	// de otros pasos del sistema, no delega en FaseService.preparar. Mandar la fase a revisión es un paso aparte.
	@Test
	void confirmarFuncionaTrasEjecutarYNoCambiaEstadoDeFase() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, List.of(
				new Object[] {1, "C001", "Cliente Uno", new BigDecimal("1000.00")},
				new Object[] {2, "C002", "Cliente Dos", new BigDecimal("2000.00")}));
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/muestreo")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"materialidadEjecucion":1500.00,"riesgoIncorreccionMaterial":"ALTO"}"""));
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/muestreo/ejecutar").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk());

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/muestreo/confirmar").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk());

		Fase fase = faseRepository.findById(e.faseId()).orElseThrow();
		assertThat(fase.getEstado()).isNull();
	}

	// Con la fase 4.2 ya APROBADO por un revisor real, guardar el cuestionario de configuración queda bloqueado — 409.
	@Test
	void muestreoSobreFaseAprobadaDevuelve409() throws Exception {
		Escenario e = armarEscenario();
		Usuario revisor = crearUsuario();
		mockMvc.perform(post("/api/v1/proyectos/" + e.proyectoId() + "/miembros")
				.header("Authorization", "Bearer " + e.token())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"usuarioId\":%d,\"rol\":\"GERENTE\"}".formatted(revisor.getId())));
		String tokenRevisor = token(revisor.getEmail());

		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/preparar").header("Authorization", "Bearer " + e.token()));
		mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/aprobar").header("Authorization", "Bearer " + tokenRevisor));

		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/muestreo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"materialidadEjecucion":1500.00,"riesgoIncorreccionMaterial":"ALTO"}"""))
				.andExpect(status().isConflict());
	}

	// Un usuario ajeno al proyecto no puede ver el cuestionario de muestreo de una de sus fases — 403.
	@Test
	void noMiembroRecibe403() throws Exception {
		Escenario e = armarEscenario();
		Usuario ajeno = crearUsuario();
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/muestreo").header("Authorization", "Bearer " + token(ajeno.getEmail())))
				.andExpect(status().isForbidden());
	}

	// GET antes del primer PUT devuelve 200 con los campos del cuestionario en null, no 404.
	@Test
	void configuracionVaciaAntesDeGuardar() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/muestreo").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.materialidadEjecucion").doesNotExist())
				.andExpect(jsonPath("$.calculo").doesNotExist())
				.andExpect(jsonPath("$.ejecucion").doesNotExist());
	}

	// Bloqueo optimista del cuestionario (2026-09-16): con la versión del último guardado funciona; con una vieja
	// da 409 y no escribe nada.
	@Test
	void configuracionConVersionDesactualizadaDaConflictoYNoAlteraLosDatos() throws Exception {
		Escenario e = armarEscenario();
		String primera = mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/muestreo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"materialidadEjecucion":500.00,"riesgoIncorreccionMaterial":"ALTO","version":null}"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.version").isNotEmpty())
				.andReturn()
				.getResponse()
				.getContentAsString();
		String versionVieja = JsonPath.read(primera, "$.version");

		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/muestreo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"materialidadEjecucion":700.00,"riesgoIncorreccionMaterial":"ALTO","version":"%s"}""".formatted(versionVieja)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.version").value(org.hamcrest.Matchers.not(versionVieja)));

		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/muestreo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"materialidadEjecucion":1.00,"riesgoIncorreccionMaterial":"ALTO","version":"%s"}""".formatted(versionVieja)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Conflicto de edición"));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/muestreo").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.materialidadEjecucion").value(700.00));
	}

	/**
	 * El vocabulario del enum se valida en el borde HTTP: "MEDIO" no existe (es ALTO/MODERADO/BAJO).
	 *
	 * <p>Este caso se reportó como un 500 el 2026-09-09, pero dejó de serlo el 2026-09-11, cuando
	 * GlobalExceptionHandler ganó el manejo de HttpMessageNotReadableException. El test entra recién
	 * ahora porque la corrección nunca se fijó para este endpoint, y la deuda siguió anotada dos
	 * semanas de más: sin un test, "ya está arreglado" es una creencia, no un hecho. Hermano de
	 * RiesgoControllerTest.nivelDeRiesgoInvalidoDevuelve400, que cubre el mismo valor en otro módulo.
	 */
	@Test
	void riesgoIncorreccionMaterialInvalidoDevuelve400() throws Exception {
		Escenario e = armarEscenario();

		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/muestreo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"materialidadEjecucion":500.00,"riesgoIncorreccionMaterial":"MEDIO","version":null}"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.title").value("Cuerpo inválido"))
				// El valor recibido no se repite en la respuesta (criterio del 2026-09-16).
				.andExpect(jsonPath("$.detail").value(not(containsString("MEDIO"))));
	}

	// --- Elegir la hoja (2026-09-22) --------------------------------------------------------------

	/**
	 * Un libro como los reales: una carátula primero, una hoja auxiliar oculta, y la población recién en la tercera
	 * (índice 2), con el mismo layout que {@link #construirExcelPoblacion}. Con {@code ocultaPrimero} la oculta va
	 * delante de todo, para probar que "sin elegir" no cae en ella.
	 */
	private byte[] construirExcelConVariasHojas(boolean ocultaPrimero) throws IOException {
		try (XSSFWorkbook workbook = new XSSFWorkbook()) {
			if (ocultaPrimero) {
				workbook.createSheet("Aux").createRow(0).createCell(0).setCellValue("tabla auxiliar");
				workbook.setSheetHidden(0, true);
			} else {
				workbook.createSheet("Carátula").createRow(0).createCell(0).setCellValue("Informe de auditoría");
				workbook.createSheet("Aux").createRow(0).createCell(0).setCellValue("tabla auxiliar");
				workbook.setSheetHidden(1, true);
			}
			Sheet sheet = workbook.createSheet("Poblacion");
			sheet.createRow(0).createCell(0).setCellValue("Empresa Demo S.A.");
			sheet.createRow(1).createCell(0).setCellValue("Al 31/12/2026");
			Row header = sheet.createRow(2);
			header.createCell(1).setCellValue("Nro");
			header.createCell(2).setCellValue("Codigo");
			header.createCell(4).setCellValue("Cliente");
			header.createCell(6).setCellValue("Saldo");
			for (int i = 0; i < 2; i++) {
				Row row = sheet.createRow(3 + i);
				row.createCell(1).setCellValue(i + 1);
				row.createCell(2).setCellValue("C00" + (i + 1));
				row.createCell(4).setCellValue("Cliente " + (i + 1));
				row.createCell(6).setCellValue(1000.0 * (i + 1));
			}
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			workbook.write(out);
			return out.toByteArray();
		}
	}

	// ---- Formato del archivo: se decide por el contenido, no por el MIME del navegador (2026-09-24) ----

	private static final String MIME_XLSM = "application/vnd.ms-excel.sheet.macroEnabled.12";

	/**
	 * El defecto, escrito como test. En Windows el navegador saca el MIME del registro: en una máquina sin Excel
	 * instalado, un .xlsx legítimo llega como octet-stream. Antes se rechazaba con "solo se aceptan archivos .xlsx",
	 * sobre el .xlsx que el usuario acababa de subir. Comprobado con la planilla real de la cátedra.
	 */
	@Test
	void vistaPreviaAceptaUnXlsxQueElNavegadorDeclaraComoOctetStream() throws Exception {
		Escenario e = armarEscenario();
		byte[] excel = construirExcelPoblacion(
				List.<Object[]>of(new Object[] {1, "C001", "Cliente Uno", new BigDecimal("1000.00")}));

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion/vista-previa")
						.file(new MockMultipartFile("archivo", "poblacion.xlsx", "application/octet-stream", excel))
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.filas[2].celdas[1]").value("Nro"));
	}

	/**
	 * Y se importa igual: el MIME que se guarda en la evidencia es el canónico, no el que dijo el navegador. Sin
	 * eso la importación parseaba el archivo entero bien y fallaba recién al archivarlo, porque EvidenciaService
	 * no acepta octet-stream.
	 */
	@Test
	void importarAceptaOctetStreamYArchivaLaEvidenciaConElMimeCanonico() throws Exception {
		Escenario e = armarEscenario();
		byte[] excel = construirExcelPoblacion(
				List.<Object[]>of(new Object[] {1, "C001", "Cliente Uno", new BigDecimal("1000.00")}));

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion")
						.file(new MockMultipartFile("archivo", "poblacion.xlsx", "application/octet-stream", excel))
						.param("filaHeader", "3")
						.param("colNumeroFila", "1")
						.param("colCodigo", "2")
						.param("colCliente", "4")
						.param("colSaldo", "6")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.totalRegistrosPoblacion").value(1));

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/evidencias?contexto=POBLACION_MUESTREO")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].tipoMime").value(MIME_XLSX));
	}

	/** Un .xlsm es el mismo formato OOXML por dentro; lo único que lo bloqueaba era su MIME. */
	@Test
	void vistaPreviaAceptaUnXlsmConMacros() throws Exception {
		Escenario e = armarEscenario();
		byte[] excel = construirExcelPoblacion(
				List.<Object[]>of(new Object[] {1, "C001", "Cliente Uno", new BigDecimal("1000.00")}));

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion/vista-previa")
						.file(new MockMultipartFile("archivo", "poblacion.xlsm", MIME_XLSM, excel))
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk());
	}

	/**
	 * Lo que se gana al mirar el contenido no es solo aceptar más: es rechazar con precisión. Un Excel 97-2003 es
	 * un documento OLE2 y esta vía no lo lee, así que el mensaje dice qué hacer, no solo que no.
	 */
	@Test
	void unExcel97Rechaza400DiciendoComoConvertirlo() throws Exception {
		Escenario e = armarEscenario();
		byte[] ole2 = {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1, 0x00};

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion/vista-previa")
						.file(new MockMultipartFile("archivo", "poblacion.xls", MIME_XLSX, ole2))
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("97-2003")))
				.andExpect(jsonPath("$.detail").value(containsString(".xlsx")));
	}

	/** Un MIME correcto ya no alcanza para colar cualquier cosa: lo que manda es el contenido. */
	@Test
	void unCsvDisfrazadoDeXlsxRechaza400() throws Exception {
		Escenario e = armarEscenario();
		byte[] csv = "Nro,Cliente,Saldo\n1,Uno,1000.00\n".getBytes(StandardCharsets.UTF_8);

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion/vista-previa")
						.file(new MockMultipartFile("archivo", "poblacion.xlsx", MIME_XLSX, csv))
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString(".csv")));
	}

	/**
	 * Un ZIP que no es un libro de Excel pasa la firma —también empieza con PK— y muere dentro de POI. Al importar
	 * eso era un 500: la vista previa lo convertía en 400 desde el principio y la importación no.
	 */
	@Test
	void importarUnZipQueNoEsExcelDevuelve400YNo500() throws Exception {
		Escenario e = armarEscenario();
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		try (ZipOutputStream zip = new ZipOutputStream(out)) {
			zip.putNextEntry(new ZipEntry("hola.txt"));
			zip.write("no soy un excel".getBytes(StandardCharsets.UTF_8));
			zip.closeEntry();
		}

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion")
						.file(new MockMultipartFile("archivo", "poblacion.xlsx", MIME_XLSX, out.toByteArray()))
						.param("filaHeader", "3")
						.param("colSaldo", "6")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest());
	}

	// ---- La cabecera puede estar más abajo de la primera tanda (2026-09-24) ----

	/** Una planilla con carátula larga: 21 filas de membrete y el encabezado recién en la 22. */
	private byte[] construirExcelConCaratulaLarga() throws IOException {
		try (XSSFWorkbook workbook = new XSSFWorkbook()) {
			Sheet sheet = workbook.createSheet("Poblacion");
			for (int i = 0; i < 21; i++) {
				sheet.createRow(i).createCell(0).setCellValue("Membrete " + (i + 1));
			}
			Row header = sheet.createRow(21);
			header.createCell(0).setCellValue("Nro");
			header.createCell(1).setCellValue("Cliente");
			header.createCell(2).setCellValue("Saldo");
			Row fila = sheet.createRow(22);
			fila.createCell(0).setCellValue(1);
			fila.createCell(1).setCellValue("Cliente Uno");
			fila.createCell(2).setCellValue(1000.00);
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			workbook.write(out);
			return out.toByteArray();
		}
	}

	/**
	 * El defecto que motivó el cambio, escrito como test: con 15 filas fijas la fila 22 no aparecía en ninguna
	 * parte, y sin poder elegirla no había forma de importar el archivo.
	 */
	@Test
	void vistaPreviaAlcanzaUnEncabezadoMasAllaDeLaFila15() throws Exception {
		Escenario e = armarEscenario();
		MockMultipartFile archivo =
				new MockMultipartFile("archivo", "poblacion.xlsx", MIME_XLSX, construirExcelConCaratulaLarga());

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion/vista-previa")
						.file(archivo)
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.desdeFila").value(1))
				.andExpect(jsonPath("$.hastaFila").value(23))
				.andExpect(jsonPath("$.totalFilas").value(23))
				// La fila 22 (índice 21 del arreglo) es la del encabezado, y ahora viene en la tanda.
				.andExpect(jsonPath("$.filas[21].numeroFilaExcel").value(22))
				.andExpect(jsonPath("$.filas[21].celdas[0]").value("Nro"));

		// Y con esa fila elegida, la importación funciona.
		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion")
						.file(archivo)
						.param("filaHeader", "22")
						.param("colNumeroFila", "0")
						.param("colCliente", "1")
						.param("colSaldo", "2")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.totalRegistrosPoblacion").value(1));
	}

	/** Una planilla más larga que una tanda se recorre por tandas, y el total dice cuántas quedan. */
	@Test
	void laVistaPreviaSeRecorrePorTandasDe30Filas() throws Exception {
		Escenario e = armarEscenario();
		List<Object[]> filas = new ArrayList<>();
		for (int i = 1; i <= 40; i++) {
			filas.add(new Object[] {i, "C" + i, "Cliente " + i, new BigDecimal("100.00")});
		}
		MockMultipartFile archivo =
				new MockMultipartFile("archivo", "poblacion.xlsx", MIME_XLSX, construirExcelPoblacion(filas));

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion/vista-previa")
						.file(archivo)
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.filas.length()").value(30))
				.andExpect(jsonPath("$.hastaFila").value(30))
				.andExpect(jsonPath("$.totalFilas").value(43));

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion/vista-previa")
						.file(archivo)
						.param("desdeFila", "31")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.filas.length()").value(13))
				.andExpect(jsonPath("$.desdeFila").value(31))
				.andExpect(jsonPath("$.hastaFila").value(43));
	}

	/**
	 * Lo que el total cuenta es el <b>contenido</b>, no los renglones que Excel dejó creados. Medido con la
	 * planilla real de la cátedra: sus datos terminan en la fila 472 y la hoja declara 1000 filas, porque arrastra
	 * cientos formateadas y vacías. Con {@code getLastRowNum()} el usuario leía "de 1000" sobre un archivo de 472.
	 */
	@Test
	void elTotalDeFilasIgnoraLasVaciasDelFinal() throws Exception {
		Escenario e = armarEscenario();
		byte[] excel;
		try (XSSFWorkbook workbook = new XSSFWorkbook()) {
			Sheet sheet = workbook.createSheet("Poblacion");
			sheet.createRow(0).createCell(0).setCellValue("Nro");
			sheet.createRow(1).createCell(0).setCellValue("1");
			for (int i = 2; i < 300; i++) {
				sheet.createRow(i); // existe como fila, sin una sola celda escrita
			}
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			workbook.write(out);
			excel = out.toByteArray();
		}

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion/vista-previa")
						.file(new MockMultipartFile("archivo", "poblacion.xlsx", MIME_XLSX, excel))
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalFilas").value(2))
				.andExpect(jsonPath("$.hastaFila").value(2));
	}

	/** Pedir una tanda que empieza después del final no es un error: no hay filas y el total lo explica. */
	@Test
	void unaTandaMasAllaDelFinalVieneVacia() throws Exception {
		Escenario e = armarEscenario();
		byte[] excel = construirExcelPoblacion(
				List.<Object[]>of(new Object[] {1, "C001", "Cliente Uno", new BigDecimal("1000.00")}));

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion/vista-previa")
						.file(new MockMultipartFile("archivo", "poblacion.xlsx", MIME_XLSX, excel))
						.param("desdeFila", "500")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.filas.length()").value(0))
				.andExpect(jsonPath("$.totalFilas").value(4));
	}

	private MockMultipartFile libroConVariasHojas(boolean ocultaPrimero) throws IOException {
		return new MockMultipartFile("archivo", "poblacion.xlsx", MIME_XLSX, construirExcelConVariasHojas(ocultaPrimero));
	}

	// La vista previa lista solo las hojas visibles, con su posición real en el libro (la oculta del medio no aparece,
	// y "Poblacion" conserva el índice 2), y sin elegir muestra la primera.
	@Test
	void vistaPreviaListaLasHojasVisiblesYMuestraLaPrimera() throws Exception {
		Escenario e = armarEscenario();

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion/vista-previa")
						.file(libroConVariasHojas(false))
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.hojas.length()").value(2))
				.andExpect(jsonPath("$.hojas[0].indice").value(0))
				.andExpect(jsonPath("$.hojas[0].nombre").value("Carátula"))
				.andExpect(jsonPath("$.hojas[1].indice").value(2))
				.andExpect(jsonPath("$.hojas[1].nombre").value("Poblacion"))
				.andExpect(jsonPath("$.hoja").value(0))
				.andExpect(jsonPath("$.filas[0].celdas[0]").value("Informe de auditoría"));
	}

	// El caso que motivó el cambio: la población no está en la primera hoja. Se previsualiza y se importa la elegida.
	@Test
	void seImportaLaHojaElegidaYNoLaPrimera() throws Exception {
		Escenario e = armarEscenario();

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion/vista-previa")
						.file(libroConVariasHojas(false))
						.param("hoja", "2")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.hoja").value(2))
				.andExpect(jsonPath("$.filas[2].celdas[1]").value("Nro"));

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion")
						.file(libroConVariasHojas(false))
						.param("hoja", "2")
						.param("filaHeader", "3")
						.param("colNumeroFila", "1")
						.param("colCodigo", "2")
						.param("colCliente", "4")
						.param("colSaldo", "6")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.totalRegistrosPoblacion").value(2))
				.andExpect(jsonPath("$.totalMontoPoblacion").value(3000.00));
	}

	// Una hoja oculta no se ofrece, así que pedirla es un error del cliente; una que no existe, también. Los dos son
	// 400 con motivo, no un 500 ni una importación de la hoja equivocada.
	@Test
	void unaHojaOcultaOInexistenteDevuelve400() throws Exception {
		Escenario e = armarEscenario();

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion/vista-previa")
						.file(libroConVariasHojas(false))
						.param("hoja", "1")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value("La hoja 1 no existe en el archivo o está oculta"));

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion")
						.file(libroConVariasHojas(false))
						.param("hoja", "9")
						.param("filaHeader", "3")
						.param("colNumeroFila", "1")
						.param("colCodigo", "2")
						.param("colCliente", "4")
						.param("colSaldo", "6")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest());

		assertThat(muestreoRepository.findByFaseId(e.faseId())).isEmpty();
	}

	// Sin elegir, "la primera" es la primera **visible**: antes era getSheetAt(0), que acá sería la auxiliar oculta.
	@Test
	void sinElegirSeUsaLaPrimeraHojaVisible() throws Exception {
		Escenario e = armarEscenario();

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion")
						.file(libroConVariasHojas(true))
						.param("filaHeader", "3")
						.param("colNumeroFila", "1")
						.param("colCodigo", "2")
						.param("colCliente", "4")
						.param("colSaldo", "6")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.totalRegistrosPoblacion").value(2));
	}

	// --- Planillas reales (2026-09-22, a partir de la de BEBA) --------------------------------------

	/**
	 * Lo que traía la planilla real de BEBA y cortaba la importación: un cliente sin saldo (su fila 73), un saldo
	 * negativo escrito como texto con guiones tipográficos y formato boliviano (su fila 381), y la fila de totales al
	 * final. Se suma un saldo con fórmula, que antes se leía como el texto de la fórmula. Layout: encabezado en la
	 * fila 1, Nro en A, Cliente en B, Saldo en C.
	 */
	private byte[] construirPlanillaReal() throws IOException {
		try (XSSFWorkbook workbook = new XSSFWorkbook()) {
			Sheet sheet = workbook.createSheet("LISTA DE CLIENTES");
			Row header = sheet.createRow(0);
			header.createCell(0).setCellValue("Nro");
			header.createCell(1).setCellValue("CLIENTE");
			header.createCell(2).setCellValue("Saldo");
			Object[][] filas = {
				{1, "Huanca", 120.97},
				{2, "Comextro", null}, // sin saldo: se omite y se informa
				{3, "Álvarez", "-\u00AD\u2010   2.181,61"}, // texto, formato boliviano, guiones: -2181.61
				{4, "Basilio", -12.27},
				{5, "Fórmula", "=100+23.5"}, // 123.50
			};
			for (int i = 0; i < filas.length; i++) {
				Row row = sheet.createRow(i + 1);
				row.createCell(0).setCellValue((Integer) filas[i][0]);
				row.createCell(1).setCellValue((String) filas[i][1]);
				Object saldo = filas[i][2];
				if (saldo instanceof Double d) {
					row.createCell(2).setCellValue(d);
				} else if (saldo instanceof String t && t.startsWith("=")) {
					row.createCell(2).setCellFormula(t.substring(1));
				} else if (saldo instanceof String t) {
					row.createCell(2).setCellValue(t);
				}
			}
			// Fila de totales: solo el saldo, sin número ni cliente.
			sheet.createRow(filas.length + 2).createCell(2).setCellValue(9999.99);
			workbook.getCreationHelper().createFormulaEvaluator().evaluateAll(); // deja guardado el resultado, como Excel
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			workbook.write(out);
			return out.toByteArray();
		}
	}

	@Test
	void unaPlanillaRealSeImportaYAvisaLoQueDejoAfuera() throws Exception {
		Escenario e = armarEscenario();
		MockMultipartFile archivo = new MockMultipartFile("archivo", "beba.xlsx", MIME_XLSX, construirPlanillaReal());

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion")
						.file(archivo)
						.param("filaHeader", "1")
						.param("colNumeroFila", "0")
						.param("colCliente", "1")
						.param("colSaldo", "2")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				// Huanca, Álvarez, Basilio y la fórmula; Comextro y los totales, afuera.
				.andExpect(jsonPath("$.totalRegistrosPoblacion").value(4))
				// 120.97 - 2181.61 - 12.27 + 123.50
				.andExpect(jsonPath("$.totalMontoPoblacion").value(-1949.41))
				.andExpect(jsonPath("$.omitidasSinSaldo.length()").value(1))
				.andExpect(jsonPath("$.omitidasSinSaldo[0].filaExcel").value(3))
				.andExpect(jsonPath("$.omitidasSinSaldo[0].numeroRegistro").value(2))
				.andExpect(jsonPath("$.omitidasSinSaldo[0].cliente").value("Comextro"))
				.andExpect(jsonPath("$.filasNoDatos[0]").value(8))
				.andExpect(jsonPath("$.saldosNegativos").value(2))
				.andExpect(jsonPath("$.saldosEnCero").value(0));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.elementos[1].cliente").value("Álvarez"))
				.andExpect(jsonPath("$.elementos[1].saldo").value(-2181.61))
				.andExpect(jsonPath("$.elementos[3].saldo").value(123.50));
	}

	// Sin columna de número de registro, se numera con la fila del Excel; sin código, queda vacío.
	@Test
	void numeroDeRegistroCodigoYClienteSonOpcionales() throws Exception {
		Escenario e = armarEscenario();
		MockMultipartFile archivo = new MockMultipartFile("archivo", "beba.xlsx", MIME_XLSX, construirPlanillaReal());

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion")
						.file(archivo)
						.param("filaHeader", "1")
						.param("colCliente", "1")
						.param("colSaldo", "2")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.totalRegistrosPoblacion").value(4));

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.elementos[0].numeroFila").value(2))
				.andExpect(jsonPath("$.elementos[0].codigo").value(org.hamcrest.Matchers.nullValue()));
	}

	// Un cliente más largo que la columna era un 500 al insertar; ahora es un 400 que dice la fila.
	@Test
	void unClienteDemasiadoLargoDevuelve400ConLaFila() throws Exception {
		Escenario e = armarEscenario();
		byte[] excel = construirExcelPoblacion(
				List.<Object[]>of(new Object[] {1, "C001", "x".repeat(201), new BigDecimal("1000.00")}));
		MockMultipartFile archivo = new MockMultipartFile("archivo", "poblacion.xlsx", MIME_XLSX, excel);

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion")
						.file(archivo)
						.param("filaHeader", "3")
						.param("colNumeroFila", "1")
						.param("colCodigo", "2")
						.param("colCliente", "4")
						.param("colSaldo", "6")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value("Fila 4 del Excel: el cliente tiene 201 caracteres y el máximo es 200"));
	}

	// --- La ficha de la prueba (V31, 2026-09-23) ----------------------------------------------------
	// Las siete respuestas que describen QUÉ prueba es. Antes caían todas en `justificacion`.

	/**
	 * Las respuestas del papel de trabajo de la cátedra, tal cual: si alguna se perdiera por el camino, el
	 * papel de trabajo que genera el sistema dejaría de decir qué se probó.
	 */
	@Test
	void laFichaDeLaPruebaSeGuardaYSeDevuelve() throws Exception {
		Escenario e = armarEscenario();
		String body = """
				{"materialidadEjecucion":11300.00,"riesgoIncorreccionMaterial":"BAJO",				"otrosProcedimientosSustantivos":false,				"finalidadPrueba":"Asegurar la existencia de cuentas a cobrar mediante el envio de cartas de confirmacion",				"cuentaExaminada":"ACTIVOS FIJOS E INTANGIBLES",				"objetivoPrueba":"Los bienes raices que aparecen en el balance son propiedad de la entidad",				"poblacionProbada":"LA EXISTENCIA DE LOS ACTIVOS FIJOS",				"unidadMuestreo":"SALDOS DE CUENTA SEGUN REGISTROS EN LIBROS",				"procedimiento":"Inspeccionar escrituras, contratos de compra, documentos legales y polizas de seguro",				"definicionError":"DIFERENCIA DE LO RECONTADO CON LO REGISTRADO",				"justificacion":"Riesgo bajo segun la matriz de 4.3"}""";
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/muestreo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/muestreo").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.cuentaExaminada").value("ACTIVOS FIJOS E INTANGIBLES"))
				.andExpect(jsonPath("$.objetivoPrueba")
						.value("Los bienes raices que aparecen en el balance son propiedad de la entidad"))
				.andExpect(jsonPath("$.poblacionProbada").value("LA EXISTENCIA DE LOS ACTIVOS FIJOS"))
				.andExpect(jsonPath("$.unidadMuestreo").value("SALDOS DE CUENTA SEGUN REGISTROS EN LIBROS"))
				.andExpect(jsonPath("$.definicionError").value("DIFERENCIA DE LO RECONTADO CON LO REGISTRADO"))
				.andExpect(jsonPath("$.finalidadPrueba").value(org.hamcrest.Matchers.startsWith("Asegurar la existencia")))
				.andExpect(jsonPath("$.procedimiento").value(org.hamcrest.Matchers.startsWith("Inspeccionar escrituras")))
				// La justificación sigue siendo suya: la ficha no se la reparte.
				.andExpect(jsonPath("$.justificacion").value("Riesgo bajo segun la matriz de 4.3"));
	}

	/** La ficha es descriptiva: no toca el cálculo ni invalida una muestra ya ejecutada por sí sola. */
	@Test
	void laFichaNoEntraEnElCalculo() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/muestreo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"materialidadEjecucion":11300.00,"riesgoIncorreccionMaterial":"ALTO",								"otrosProcedimientosSustantivos":false,"cuentaExaminada":"Activo fijo"}"""))
				.andExpect(status().isOk())
				// Riesgo alto y sin otros procedimientos: 5 % y factor 3,00, la ficha no cambia nada.
				.andExpect(jsonPath("$.calculo.factorConfiabilidad").value(3.00))
				.andExpect(jsonPath("$.cuentaExaminada").value("Activo fijo"));
	}

	/** Sin ficha, los siete campos vienen en null y la sub-fase sigue siendo válida. */
	@Test
	void sinFichaLosCamposVienenEnNulo() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/muestreo").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.cuentaExaminada").doesNotExist())
				.andExpect(jsonPath("$.objetivoPrueba").doesNotExist())
				.andExpect(jsonPath("$.definicionError").doesNotExist());
	}

	/** Pasarse del tope da 400 nombrando el campo, no un 500 opaco. */
	@Test
	void unaFichaDemasiadoLargaDevuelve400() throws Exception {
		Escenario e = armarEscenario();
		String largo = "A".repeat(5001);
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/muestreo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"cuentaExaminada\":\"" + largo + "\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("cuentaExaminada")));
	}

	/** Importa una población con el mapeo estándar de {@code construirExcelPoblacion}. */
	private void importarPoblacion(Escenario e, byte[] excel) throws Exception {
		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreo/poblacion")
						.file(new MockMultipartFile("archivo", "poblacion.xlsx", MIME_XLSX, excel))
						.param("filaHeader", "3")
						.param("colNumeroFila", "1")
						.param("colCodigo", "2")
						.param("colCliente", "4")
						.param("colSaldo", "6")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated());
	}

	// --- La revisión aritmética de la población (2026-09-24) ----------------------------------------
	// Seis reglas, ninguna con umbral inventado. Ocupa el lugar que el diseño le daba a la IA en 4.2.

	/** Con la población cargada y sin cuestionario, las reglas sin umbral ya señalan lo que corresponde. */
	@Test
	void laRevisionSenalaNegativosYDuplicadosSinCuestionario() throws Exception {
		Escenario e = armarEscenario();
		byte[] excel = construirExcelPoblacion(List.of(
				new Object[] {1, "C001", "Cliente Uno", new BigDecimal("120.97")},
				new Object[] {2, "C002", "Cliente Dos", new BigDecimal("2181.61")},
				new Object[] {3, "C002", "Cliente Dos otra vez", new BigDecimal("45.13")},
				new Object[] {4, "C004", "Cliente Cuatro", new BigDecimal("-12.27")}));
		importarPoblacion(e, excel);

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/muestreo/revision")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.revisados").value(4))
				// Sin cuestionario no hay umbrales, y la respuesta lo dice en vez de inventarlos.
				.andExpect(jsonPath("$.intervalo").doesNotExist())
				.andExpect(jsonPath("$.materialidadEjecucion").doesNotExist())
				// El negativo y los dos que comparten código.
				.andExpect(jsonPath("$.candidatos.length()").value(3));
	}

	/** Con el cuestionario completo aparecen las dos reglas que usan un umbral del modelo. */
	@Test
	void conCuestionarioLaRevisionUsaElIntervaloYLaMaterialidad() throws Exception {
		Escenario e = armarEscenario();
		byte[] excel = construirExcelPoblacion(List.of(
				new Object[] {1, "C001", "Chico", new BigDecimal("120.97")},
				new Object[] {2, "C002", "Grande", new BigDecimal("900000.00")}));
		importarPoblacion(e, excel);
		mockMvc.perform(put("/api/v1/fases/" + e.faseId() + "/muestreo")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"materialidadEjecucion":50000.00,"riesgoIncorreccionMaterial":"ALTO",								"otrosProcedimientosSustantivos":false}"""))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/muestreo/revision")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.intervalo").exists())
				.andExpect(jsonPath("$.materialidadEjecucion").value(50000.00))
				.andExpect(jsonPath("$.candidatos[0].saldo").value(900000.00))
				.andExpect(jsonPath("$.candidatos[0].motivos", org.hamcrest.Matchers.hasItem(
						org.hamcrest.Matchers.containsString("materialidad de ejecución"))));
	}

	/** Sin población todavía, la revisión viene vacía y no da error: la sub-fase se abre antes de cargar nada. */
	@Test
	void sinPoblacionLaRevisionVieneVacia() throws Exception {
		Escenario e = armarEscenario();

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/muestreo/revision")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.revisados").value(0))
				.andExpect(jsonPath("$.importesSinCentavos").value(0))
				.andExpect(jsonPath("$.candidatos").isArray())
				.andExpect(jsonPath("$.candidatos.length()").value(0));
	}

	/**
	 * El importe redondo es un <b>recuento agregado</b>, no un motivo por elemento (2026-09-24).
	 *
	 * <p>Como motivo marcaba 93 de las 462 filas de la planilla real de la cátedra y ahogaba a los 11
	 * candidatos de verdad. Acá se fija que el recuento llegue y que esas filas <b>no</b> sean candidatas
	 * por ser redondas.
	 */
	@Test
	void losImportesRedondosSeCuentanPeroNoEnsucianLaLista() throws Exception {
		Escenario e = armarEscenario();
		byte[] excel = construirExcelPoblacion(List.of(
				new Object[] {1, "C001", "Redondo", new BigDecimal("1000.00")},
				new Object[] {2, "C002", "Redondo otra vez", new BigDecimal("2000.00")},
				new Object[] {3, "C003", "Con centavos", new BigDecimal("120.97")}));
		importarPoblacion(e, excel);

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/muestreo/revision")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.importesSinCentavos").value(2))
				// Ninguno es candidato: sin cuestionario no hay umbrales y no hay negativos ni duplicados.
				.andExpect(jsonPath("$.candidatos.length()").value(0));
	}

	/**
	 * La revisión SEÑALA: no marca nada como partida específica por su cuenta.
	 *
	 * <p>La población lleva un código repetido para que haya al menos un candidato sin cuestionario cargado.
	 * Con dos filas y una sola con centavos, la regla del importe redondo no dispara —una de dos no es
	 * <i>mayoría</i>—, y sin candidatos el test no probaría nada.
	 */
	@Test
	void laRevisionNoMarcaPartidasEspecificas() throws Exception {
		Escenario e = armarEscenario();
		byte[] excel = construirExcelPoblacion(List.of(
				new Object[] {1, "C001", "Grande", new BigDecimal("900000.00")},
				new Object[] {2, "C001", "Repetido", new BigDecimal("120.97")}));
		importarPoblacion(e, excel);

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/muestreo/revision")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.candidatos[0].yaSeleccionado").value(false));

		// Y la población sigue sin ninguna partida específica marcada.
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/muestreo")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.valorPartidasEspecificas").value(0));
	}

	/** Solo los miembros de la fase pueden verla, como el resto del muestreo. */
	@Test
	void unExtranoNoPuedeVerLaRevision() throws Exception {
		Escenario e = armarEscenario();
		Usuario otro = crearUsuario();

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/muestreo/revision")
						.header("Authorization", "Bearer " + token(otro.getEmail())))
				.andExpect(status().isForbidden());
	}
}
