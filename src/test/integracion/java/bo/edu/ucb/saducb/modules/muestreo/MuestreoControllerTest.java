package bo.edu.ucb.saducb.modules.muestreo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
import org.springframework.jdbc.core.JdbcTemplate;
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

	@Autowired
	private JdbcTemplate jdbcTemplate;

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
	private record Escenario(String token, Long faseId, Long proyectoId, Long muestreoId) {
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
		Long faseId = fases.get(7).getId();
		String creado = mockMvc.perform(post("/api/v1/fases/" + faseId + "/muestreos")
						.header("Authorization", "Bearer " + token)
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"Cuentas por cobrar\"}"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return new Escenario(token, faseId, proyectoId, ((Number) JsonPath.read(creado, "$.id")).longValue());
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
		mockMvc.perform(multipart("/api/v1/muestreos/" + e.muestreoId() + "/poblacion")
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

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreos/vista-previa")
						.file(archivo)
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.filas[2].celdas[1]").value("Nro"))
				.andExpect(jsonPath("$.filas[2].celdas[4]").value("Cliente"))
				.andExpect(jsonPath("$.hojas.length()").value(1))
				.andExpect(jsonPath("$.hoja").value(0));

		// Solo el muestreo del escenario, sin población.
		assertThat(poblacionElementoRepository.countByMuestreoId(e.muestreoId())).isZero();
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

		mockMvc.perform(multipart("/api/v1/muestreos/" + e.muestreoId() + "/poblacion")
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

		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/poblacion").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.totalElementos").value(3))
				.andExpect(jsonPath("$.elementos[0].codigo").value("C001"))
				.andExpect(jsonPath("$.elementos[0].cliente").value("Cliente Uno"));

		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/evidencias?contexto=POBLACION_MUESTREO")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.length()").value(1));
	}

	// --- La población filtrada y ordenada para mostrarla (2026-10-02, B6) ------------------------------------------

	private org.springframework.test.web.servlet.ResultActions verPoblacion(Escenario e, String... parametros) throws Exception {
		var pedido = get("/api/v1/muestreos/" + e.muestreoId() + "/poblacion").header("Authorization", "Bearer " + e.token());
		for (int i = 0; i + 1 < parametros.length; i += 2) pedido = pedido.param(parametros[i], parametros[i + 1]);
		return mockMvc.perform(pedido);
	}

	// Un número encuentra ese registro; un texto, el código o la descripción, sin distinguir mayúsculas.
	@Test
	void laPoblacionSeBuscaPorNumeroDeRegistroCodigoODescripcion() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(25));

		verPoblacion(e, "buscar", " 12 ")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElementos").value(1))
				.andExpect(jsonPath("$.elementos[0].posicion").value(12));
		// "Cliente 2" y "Cliente 20" a "Cliente 25".
		verPoblacion(e, "buscar", "CLIENTE 2").andExpect(jsonPath("$.totalElementos").value(7));
		verPoblacion(e, "buscar", "c01").andExpect(jsonPath("$.totalElementos").value(10));
		// El total de la población no cambia con el filtro: es el de toda la población.
		verPoblacion(e, "buscar", "c01").andExpect(jsonPath("$.totalRegistrosPoblacion").value(25));
	}

	// Lo que se escribe se busca literal: un % o un _ no son comodines.
	@Test
	void losComodinesDelLikeSeBuscanLiterales() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(5));

		verPoblacion(e, "buscar", "%").andExpect(jsonPath("$.totalElementos").value(0));
		verPoblacion(e, "buscar", "_").andExpect(jsonPath("$.totalElementos").value(0));
		verPoblacion(e, "buscar", "!").andExpect(jsonPath("$.totalElementos").value(0));
	}

	@Test
	void laPoblacionSeFiltraPorPartidasEspecificas() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(10));
		marcarEspecificas(e, 3, 7);

		verPoblacion(e, "soloPartidas", "true")
				.andExpect(jsonPath("$.totalElementos").value(2))
				.andExpect(jsonPath("$.elementos[0].posicion").value(3))
				.andExpect(jsonPath("$.elementos[1].posicion").value(7));
		verPoblacion(e)
				.andExpect(jsonPath("$.totalElementos").value(10))
				.andExpect(jsonPath("$.partidasEspecificas").value(2));
	}

	// Por cualquier columna, en los dos sentidos y con las celdas vacías al final en los dos: la del Excel (c6, en el
	// JSONB) y la columna real (saldo) dan lo mismo.
	@Test
	void laPoblacionSeOrdenaPorCualquierColumnaConLosVaciosAlFinal() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(6));
		PoblacionElemento sinSaldo = poblacionElementoRepository.findByMuestreoIdOrderByPosicion(e.muestreoId()).get(5);
		sinSaldo.setSaldo(null);
		List<Object> datos = new ArrayList<>(sinSaldo.getDatos());
		datos.set(6, null);
		sinSaldo.setDatos(datos);
		poblacionElementoRepository.save(sinSaldo);

		for (String columna : List.of("c6", "saldo")) {
			verPoblacion(e, "ordenarPor", columna, "direccion", "DESC")
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.elementos[0].posicion").value(5))
					.andExpect(jsonPath("$.elementos[4].posicion").value(1))
					.andExpect(jsonPath("$.elementos[5].posicion").value(6));
			verPoblacion(e, "ordenarPor", columna, "direccion", "ASC")
					.andExpect(jsonPath("$.elementos[0].posicion").value(1))
					.andExpect(jsonPath("$.elementos[5].posicion").value(6));
		}
		verPoblacion(e).andExpect(jsonPath("$.elementos[0].posicion").value(1));
	}

	// Una columna de texto se ordena como texto («Cliente 10» antes que «Cliente 2») y una numérica como número.
	@Test
	void cadaColumnaSeOrdenaSegunSuTipo() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(12));

		verPoblacion(e, "ordenarPor", "c4")
				.andExpect(jsonPath("$.elementos[0].posicion").value(1))
				.andExpect(jsonPath("$.elementos[1].posicion").value(10));
		verPoblacion(e, "ordenarPor", "c1", "direccion", "DESC").andExpect(jsonPath("$.elementos[0].posicion").value(12));
	}

	// La importación dice qué columnas son numéricas (V45): al menos un número y ningún texto.
	@Test
	void laRespuestaDiceQueColumnasSonNumericas() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(3));

		verPoblacion(e)
				.andExpect(jsonPath("$.columnasNumericas[0]").value(false)) // «X»: guiones
				.andExpect(jsonPath("$.columnasNumericas[1]").value(true)) // «Nro»
				.andExpect(jsonPath("$.columnasNumericas[3]").value(false)) // «Fecha», escrita como texto
				.andExpect(jsonPath("$.columnasNumericas[4]").value(false)) // «Cliente»
				.andExpect(jsonPath("$.columnasNumericas[6]").value(true)); // «Saldo»
	}

	// Los filtros por columna, de texto y numéricos, combinados con Y: dos sobre la misma columna arman un rango.
	@Test
	void laPoblacionSeFiltraPorColumna() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(12));

		// Saldos de 100 a 1.200: entre 500 y 800 quedan cuatro.
		verPoblacion(e, "filtro", "c6:MAYOR_O_IGUAL:500", "filtro", "c6:MENOR_O_IGUAL:800")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.totalElementos").value(4))
				.andExpect(jsonPath("$.elementos[0].posicion").value(5));
		verPoblacion(e, "filtro", "c6:MAYOR:1000").andExpect(jsonPath("$.totalElementos").value(2));
		verPoblacion(e, "filtro", "c6:IGUAL:300").andExpect(jsonPath("$.elementos[0].posicion").value(3));
		// «Cliente 1», «Cliente 10», «Cliente 11» y «Cliente 12», sin distinguir mayúsculas.
		verPoblacion(e, "filtro", "c4:CONTIENE:CLIENTE 1").andExpect(jsonPath("$.totalElementos").value(4));
		verPoblacion(e, "filtro", "c4:NO_CONTIENE:cliente 1").andExpect(jsonPath("$.totalElementos").value(8));
		verPoblacion(e, "filtro", "c4:EMPIEZA:cliente 2").andExpect(jsonPath("$.totalElementos").value(1));
		verPoblacion(e, "filtro", "c2:IGUAL:c005").andExpect(jsonPath("$.elementos[0].posicion").value(5));
		// Lo que se escribe se busca literal: un % no es un comodín.
		verPoblacion(e, "filtro", "c4:CONTIENE:%").andExpect(jsonPath("$.totalElementos").value(0));
		// Las columnas de siempre y el número de registro también se filtran.
		verPoblacion(e, "filtro", "saldo:MENOR:300").andExpect(jsonPath("$.totalElementos").value(2));
		verPoblacion(e, "filtro", "posicion:MAYOR:10").andExpect(jsonPath("$.totalElementos").value(2));
		// Un filtro se suma a las partidas específicas (y a la búsqueda).
		marcarEspecificas(e, 2, 10, 11);
		verPoblacion(e, "filtro", "c4:CONTIENE:cliente 1", "soloPartidas", "true")
				.andExpect(jsonPath("$.totalElementos").value(2));
		verPoblacion(e, "filtro", "c4:CONTIENE:cliente 1", "buscar", "C011")
				.andExpect(jsonPath("$.totalElementos").value(1));
	}

	// Lo que no tiene sentido se rechaza con 400 y dice por qué, en vez de devolver una tabla vacía o un 500.
	@Test
	void unFiltroOUnOrdenSinSentidoDevuelven400() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(2));

		verPoblacion(e, "ordenarPor", "c99")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("ordenarPor")));
		verPoblacion(e, "direccion", "AL_AZAR").andExpect(status().isBadRequest());
		verPoblacion(e, "filtro", "c99:CONTIENE:x").andExpect(status().isBadRequest());
		verPoblacion(e, "filtro", "c4:MAYOR:5")
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("no es una columna numérica")));
		verPoblacion(e, "filtro", "c6:MAYOR:abc").andExpect(status().isBadRequest());
		verPoblacion(e, "filtro", "c4:PARECIDO:x").andExpect(status().isBadRequest());
		verPoblacion(e, "filtro", "sin-formato").andExpect(status().isBadRequest());
		verPoblacion(e, "filtro", "c4:CONTIENE: ").andExpect(status().isBadRequest());
	}

	// V45 completa qué columnas son numéricas en las poblaciones ya importadas, con la misma regla que la importación.
	// Se prueba borrando el dato de una población recién importada y corriendo otra vez el UPDATE de la migración.
	@Test
	void laMigracionV45CompletaLasColumnasNumericasDeLasPoblacionesAnteriores() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(3));
		List<Boolean> alImportar = muestreoRepository.findById(e.muestreoId()).orElseThrow().getColumnasNumericasPoblacion();
		jdbcTemplate.update("UPDATE muestreo SET columnas_numericas_poblacion = NULL WHERE id = ?", e.muestreoId());

		String migracion;
		try (var entrada = getClass().getResourceAsStream("/db/migration/V45__poblacion_columnas_numericas.sql")) {
			migracion = new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
		}
		String sinComentarios = migracion.lines()
				.filter(l -> !l.strip().startsWith("--"))
				.collect(java.util.stream.Collectors.joining("\n"));
		String update = java.util.Arrays.stream(sinComentarios.split(";"))
				.map(String::strip)
				.filter(s -> s.startsWith("UPDATE"))
				.findFirst()
				.orElseThrow();
		jdbcTemplate.update(update);

		assertThat(muestreoRepository.findById(e.muestreoId()).orElseThrow().getColumnasNumericasPoblacion())
				.isEqualTo(alImportar)
				.containsExactly(false, true, false, false, false, false, true);
	}

	// Un saldo que no es un monto («N/A») entra sin saldo y se avisa (2026-10-09); pero si ninguno lo es, la columna
	// elegida no es la de los importes: 400 con la fila del Excel (4 = la primera después del encabezado en la 3).
	@Test
	void subirPoblacionSinNingunSaldoLegibleRechaza400() throws Exception {
		Escenario e = armarEscenario();
		byte[] excel = construirExcelPoblacionConSaldoInvalido();
		MockMultipartFile archivo = new MockMultipartFile("archivo", "poblacion.xlsx", MIME_XLSX, excel);

		mockMvc.perform(multipart("/api/v1/muestreos/" + e.muestreoId() + "/poblacion")
						.file(archivo)
						.param("filaHeader", "3")
						.param("colNumeroFila", "1")
						.param("colCodigo", "2")
						.param("colCliente", "4")
						.param("colSaldo", "6")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("en la fila 4 dice «N/A»")));
	}

	// Saldos que no son un monto, junto a otros que sí (decisión del autor, 2026-10-09): entran sin saldo y la respuesta
	// dice cuáles, con su fila y lo que decían. Una columna A vacía no se guarda, y el importe sigue siendo el importe.
	@Test
	void losSaldosQueNoSonUnMontoEntranSinSaldoYSeAvisan() throws Exception {
		Escenario e = armarEscenario();
		byte[] excel;
		try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			Sheet sheet = workbook.createSheet("Poblacion");
			Row header = sheet.createRow(0);
			header.createCell(1).setCellValue("Nro");
			header.createCell(2).setCellValue("Cliente");
			header.createCell(3).setCellValue("Saldo");
			Object[][] filas = {{1, "Uno", 100.0}, {2, "Dos", "N/A"}, {3, "Tres", 300.0}, {4, "Cuatro", "s/d"}};
			for (int i = 0; i < filas.length; i++) {
				Row row = sheet.createRow(i + 1);
				row.createCell(1).setCellValue((Integer) filas[i][0]);
				row.createCell(2).setCellValue((String) filas[i][1]);
				if (filas[i][2] instanceof Double d) {
					row.createCell(3).setCellValue(d);
				} else {
					row.createCell(3).setCellValue((String) filas[i][2]);
				}
			}
			workbook.write(out);
			excel = out.toByteArray();
		}
		mockMvc.perform(multipart("/api/v1/muestreos/" + e.muestreoId() + "/poblacion")
						.file(new MockMultipartFile("archivo", "poblacion.xlsx", MIME_XLSX, excel))
						.param("filaHeader", "1")
						.param("colNumeroFila", "1")
						.param("colCliente", "2")
						.param("colSaldo", "3")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.totalRegistrosPoblacion").value(4))
				.andExpect(jsonPath("$.totalMontoPoblacion").value(400.0))
				.andExpect(jsonPath("$.sinSaldo").value(2))
				.andExpect(jsonPath("$.saldosIlegibles.length()").value(2))
				.andExpect(jsonPath("$.saldosIlegibles[0].fila").value(3))
				.andExpect(jsonPath("$.saldosIlegibles[0].valor").value("N/A"))
				.andExpect(jsonPath("$.saldosIlegibles[1].valor").value("s/d"));
		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/poblacion").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.columnas.length()").value(3))
				.andExpect(jsonPath("$.columnas[0]").value("Nro"))
				.andExpect(jsonPath("$.etiquetas.importe").value("Saldo"))
				.andExpect(jsonPath("$.etiquetas.indiceImporte").value(2));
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
		Muestreo muestreo = muestreoRepository.findById(e.muestreoId()).orElseThrow();
		List<PoblacionElemento> elementos = poblacionElementoRepository.findByMuestreoIdOrderByPosicion(muestreo.getId());
		Long id1 = elementos.get(0).getId();
		Long id2 = elementos.get(1).getId();
		Long id3 = elementos.get(2).getId();

		mockMvc.perform(post("/api/v1/muestreos/" + e.muestreoId() + "/partidas-especificas")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"poblacionElementoIds\":[%d]}".formatted(id1)))
				.andExpect(status().isNoContent());

		List<PoblacionElemento> despues1 = poblacionElementoRepository.findByMuestreoIdOrderByPosicion(muestreo.getId());
		assertThat(despues1.stream().filter(PoblacionElemento::isSeleccionado).map(PoblacionElemento::getId).toList())
				.containsExactly(id1);

		mockMvc.perform(post("/api/v1/muestreos/" + e.muestreoId() + "/partidas-especificas")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"poblacionElementoIds\":[%d,%d]}".formatted(id2, id3)))
				.andExpect(status().isNoContent());

		List<PoblacionElemento> despues2 = poblacionElementoRepository.findByMuestreoIdOrderByPosicion(muestreo.getId());
		assertThat(despues2.stream().filter(PoblacionElemento::isSeleccionado).map(PoblacionElemento::getId).toList())
				.containsExactlyInAnyOrder(id2, id3);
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

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreos/vista-previa")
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

		mockMvc.perform(multipart("/api/v1/muestreos/" + e.muestreoId() + "/poblacion")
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

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreos/vista-previa")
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

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreos/vista-previa")
						.file(new MockMultipartFile("archivo", "poblacion.xls", MIME_XLSX, ole2))
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("97-2003")))
				.andExpect(jsonPath("$.detail").value(containsString(".xlsx")));
	}

	// Formatos que antes daban un error confuso (2026-10-08): cada uno dice qué es y qué hacer.
	@Test
	void losFormatosQueNoSonUnaPoblacionDicenQueSonYQueHacer() throws Exception {
		Escenario e = armarEscenario();
		java.io.ByteArrayOutputStream ods = new java.io.ByteArrayOutputStream();
		try (java.util.zip.ZipOutputStream z = new java.util.zip.ZipOutputStream(ods)) {
			// Como lo exige el formato: «mimetype» primero y sin comprimir.
			byte[] tipo = "application/vnd.oasis.opendocument.spreadsheet".getBytes(StandardCharsets.US_ASCII);
			java.util.zip.ZipEntry entrada = new java.util.zip.ZipEntry("mimetype");
			entrada.setMethod(java.util.zip.ZipEntry.STORED);
			entrada.setSize(tipo.length);
			java.util.zip.CRC32 crc = new java.util.zip.CRC32();
			crc.update(tipo);
			entrada.setCrc(crc.getValue());
			z.putNextEntry(entrada);
			z.write(tipo);
			z.closeEntry();
		}
		byte[] cifrado = new byte[1024];
		System.arraycopy(new byte[] {(byte) 0xD0, (byte) 0xCF, 0x11, (byte) 0xE0, (byte) 0xA1, (byte) 0xB1, 0x1A, (byte) 0xE1}, 0, cifrado, 0, 8);
		byte[] nombre = "EncryptedPackage".getBytes(StandardCharsets.UTF_16LE);
		System.arraycopy(nombre, 0, cifrado, 512, nombre.length);
		byte[] html = "<html><body><table><tr><td>1</td></tr></table></body></html>".getBytes(StandardCharsets.UTF_8);

		for (Object[] caso : new Object[][] {
				{ods.toByteArray(), "LibreOffice"}, {cifrado, "contraseña"}, {html, "página web"}}) {
			mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreos/vista-previa")
							.file(new MockMultipartFile("archivo", "poblacion.xls", MIME_XLSX, (byte[]) caso[0]))
							.header("Authorization", "Bearer " + e.token()))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.detail").value(containsString((String) caso[1])));
		}
	}

	// El rango usa «Reg.» (1..N): con la población importada, uno que no cabe se rechaza al guardar, explicándolo.
	@Test
	void unRangoQueNoCabeEnLaPoblacionSeRechazaAlGuardar() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(20));
		mockMvc.perform(put("/api/v1/muestreos/" + e.muestreoId())
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"Cuentas por cobrar\",\"registroDesde\":25}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("«Reg.»")));
		mockMvc.perform(put("/api/v1/muestreos/" + e.muestreoId())
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"Cuentas por cobrar\",\"registroHasta\":21}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("El registro final (21)")));
	}

	// La pantalla estima con las posiciones de las partidas cuántos pueden salir con un rango sin guardar (2026-10-08).
	@Test
	void laConfiguracionTraeLasPosicionesDeLasPartidasEspecificas() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(10));
		marcarEspecificas(e, 2, 9);
		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId()).header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.posicionesPartidas.length()").value(2))
				.andExpect(jsonPath("$.posicionesPartidas[0]").value(2))
				.andExpect(jsonPath("$.posicionesPartidas[1]").value(9));
	}

	/**
	 * Un CSV se acepta desde el 2026-10-01, aunque venga con nombre o tipo de Excel: lo que manda es el contenido. Se
	 * convierte a una hoja y se ve igual que un Excel.
	 */
	@Test
	void unCsvSeAceptaYSeVeComoUnaHoja() throws Exception {
		Escenario e = armarEscenario();
		byte[] csv = "Código;Cliente;Saldo\nC1;Uno;1.000,00\n".getBytes(StandardCharsets.UTF_8);

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreos/vista-previa")
						.file(new MockMultipartFile("archivo", "poblacion.xlsx", MIME_XLSX, csv))
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.hojas[0].nombre").value("CSV"))
				.andExpect(jsonPath("$.filas[0].celdas[1]").value("Cliente"))
				.andExpect(jsonPath("$.filas[1].celdas[0]").value("C1"));
	}

	/**
	 * Un CSV exportado por un sistema en español: Windows-1252, punto y coma, coma decimal, un código con ceros
	 * adelante y un código de cuenta con puntos. Se importa con las tildes bien, el importe como número y los códigos
	 * como texto.
	 */
	@Test
	void unCsvDeUnSistemaContableSeImporta() throws Exception {
		Escenario e = armarEscenario();
		byte[] csv = ("Cuenta;Código;Descripción;Saldo\r\n"
				+ "1.1.01;0012;Peñaranda y Cía.;1.234,50\r\n"
				+ "1.1.02;0013;\"Bancos; cuenta corriente\";-\r\n").getBytes(java.nio.charset.Charset.forName("windows-1252"));

		mockMvc.perform(multipart("/api/v1/muestreos/" + e.muestreoId() + "/poblacion")
						.file(new MockMultipartFile("archivo", "mayor.csv", "text/csv", csv))
						.param("filaHeader", "1")
						.param("colCodigo", "1")
						.param("colCliente", "2")
						.param("colSaldo", "3")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.totalRegistrosPoblacion").value(2));

		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/poblacion").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.columnas[2]").value("Descripción"))
				.andExpect(jsonPath("$.elementos[0].codigo").value("0012"))
				.andExpect(jsonPath("$.elementos[0].cliente").value("Peñaranda y Cía."))
				.andExpect(jsonPath("$.elementos[0].saldo").value(1234.50))
				.andExpect(jsonPath("$.elementos[0].datos[0]").value("1.1.01"))
				.andExpect(jsonPath("$.elementos[1].cliente").value("Bancos; cuenta corriente"))
				.andExpect(jsonPath("$.elementos[1].saldo").value(0));
	}

	/** Lo que no es ni Excel ni texto se rechaza diciendo qué se acepta. */
	@Test
	void unArchivoBinarioQueNoEsExcelNiCsvDa400() throws Exception {
		Escenario e = armarEscenario();
		byte[] binario = {0x25, 0x50, 0x44, 0x46, 0x00, 0x01, 0x02};

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreos/vista-previa")
						.file(new MockMultipartFile("archivo", "algo.pdf", "application/pdf", binario))
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("ni un CSV")));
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

		mockMvc.perform(multipart("/api/v1/muestreos/" + e.muestreoId() + "/poblacion")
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

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreos/vista-previa")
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
		mockMvc.perform(multipart("/api/v1/muestreos/" + e.muestreoId() + "/poblacion")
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

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreos/vista-previa")
						.file(archivo)
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.filas.length()").value(30))
				.andExpect(jsonPath("$.hastaFila").value(30))
				.andExpect(jsonPath("$.totalFilas").value(43));

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreos/vista-previa")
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

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreos/vista-previa")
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

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreos/vista-previa")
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

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreos/vista-previa")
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

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreos/vista-previa")
						.file(libroConVariasHojas(false))
						.param("hoja", "2")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.hoja").value(2))
				.andExpect(jsonPath("$.filas[2].celdas[1]").value("Nro"));

		mockMvc.perform(multipart("/api/v1/muestreos/" + e.muestreoId() + "/poblacion")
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

		mockMvc.perform(multipart("/api/v1/fases/" + e.faseId() + "/muestreos/vista-previa")
						.file(libroConVariasHojas(false))
						.param("hoja", "1")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value("La hoja 1 no existe en el archivo o está oculta"));

		mockMvc.perform(multipart("/api/v1/muestreos/" + e.muestreoId() + "/poblacion")
						.file(libroConVariasHojas(false))
						.param("hoja", "9")
						.param("filaHeader", "3")
						.param("colNumeroFila", "1")
						.param("colCodigo", "2")
						.param("colCliente", "4")
						.param("colSaldo", "6")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isBadRequest());

		// Solo el muestreo del escenario, sin población.
		assertThat(poblacionElementoRepository.countByMuestreoId(e.muestreoId())).isZero();
	}

	// Sin elegir, "la primera" es la primera **visible**: antes era getSheetAt(0), que acá sería la auxiliar oculta.
	@Test
	void sinElegirSeUsaLaPrimeraHojaVisible() throws Exception {
		Escenario e = armarEscenario();

		mockMvc.perform(multipart("/api/v1/muestreos/" + e.muestreoId() + "/poblacion")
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

	// Desde V39 (muestreo aleatorio simple de registros) el cliente sin saldo se importa y cuenta: no todos los
	// registros tienen saldo. La fila de totales sigue afuera.
	@Test
	void unaPlanillaRealSeImportaConLosRegistrosSinSaldo() throws Exception {
		Escenario e = armarEscenario();
		MockMultipartFile archivo = new MockMultipartFile("archivo", "beba.xlsx", MIME_XLSX, construirPlanillaReal());

		mockMvc.perform(multipart("/api/v1/muestreos/" + e.muestreoId() + "/poblacion")
						.file(archivo)
						.param("filaHeader", "1")
						.param("colNumeroFila", "0")
						.param("colCliente", "1")
						.param("colSaldo", "2")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				// Los cinco clientes, Comextro sin saldo; los totales, afuera.
				.andExpect(jsonPath("$.totalRegistrosPoblacion").value(5))
				// 120.97 - 2181.61 - 12.27 + 123.50: el que no tiene saldo no suma
				.andExpect(jsonPath("$.totalMontoPoblacion").value(-1949.41))
				.andExpect(jsonPath("$.sinSaldo").value(1))
				.andExpect(jsonPath("$.filasNoDatos[0]").value(8))
				.andExpect(jsonPath("$.saldosNegativos").value(2))
				.andExpect(jsonPath("$.saldosEnCero").value(0));

		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/poblacion").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.elementos[1].cliente").value("Comextro"))
				.andExpect(jsonPath("$.elementos[1].saldo").value(org.hamcrest.Matchers.nullValue()))
				.andExpect(jsonPath("$.elementos[1].posicion").value(2))
				.andExpect(jsonPath("$.elementos[2].saldo").value(-2181.61))
				.andExpect(jsonPath("$.elementos[4].saldo").value(123.50));
	}

	// Sin columna de número de registro, se numera con la fila del Excel; sin código, queda vacío.
	@Test
	void numeroDeRegistroCodigoYClienteSonOpcionales() throws Exception {
		Escenario e = armarEscenario();
		MockMultipartFile archivo = new MockMultipartFile("archivo", "beba.xlsx", MIME_XLSX, construirPlanillaReal());

		mockMvc.perform(multipart("/api/v1/muestreos/" + e.muestreoId() + "/poblacion")
						.file(archivo)
						.param("filaHeader", "1")
						.param("colCliente", "1")
						.param("colSaldo", "2")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.totalRegistrosPoblacion").value(5));

		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/poblacion").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.elementos[0].numeroFila").value(2))
				.andExpect(jsonPath("$.elementos[0].codigo").value(org.hamcrest.Matchers.nullValue()));
	}

	// Un cliente más largo que la columna era un 500 al insertar; después, un 400 que rechazaba el archivo entero. Desde
	// el 2026-10-01 (activos fijos con descripciones largas) se recorta, se avisa, y la fila completa queda entera.
	@Test
	void unClienteDemasiadoLargoSeRecortaYSeAvisa() throws Exception {
		Escenario e = armarEscenario();
		byte[] excel = construirExcelPoblacion(
				List.<Object[]>of(new Object[] {1, "C001", "x".repeat(201), new BigDecimal("1000.00")}));
		MockMultipartFile archivo = new MockMultipartFile("archivo", "poblacion.xlsx", MIME_XLSX, excel);

		mockMvc.perform(multipart("/api/v1/muestreos/" + e.muestreoId() + "/poblacion")
						.file(archivo)
						.param("filaHeader", "3")
						.param("colNumeroFila", "1")
						.param("colCodigo", "2")
						.param("colCliente", "4")
						.param("colSaldo", "6")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.valoresRecortados").value(1));
		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/poblacion").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.elementos[0].cliente").value("x".repeat(199) + "…"))
				.andExpect(jsonPath("$.elementos[0].datos[4]").value("x".repeat(201)));
	}

	// --- La ficha de la prueba (V31, 2026-09-23) ----------------------------------------------------
	// Las siete respuestas que describen QUÉ prueba es. Antes caían todas en `justificacion`.

	/** Importa una población con el mapeo estándar de {@code construirExcelPoblacion}. */
	private void importarPoblacion(Escenario e, byte[] excel) throws Exception {
		mockMvc.perform(multipart("/api/v1/muestreos/" + e.muestreoId() + "/poblacion")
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

	// --- Muestreo aleatorio simple de registros, reproducible por semilla (V39) ----------------------------------
	// Acordado con auditoría (2026-09-30): como el "Random Record Sampling" de IDEA. Sin cálculo detrás, la semilla
	// reproduce la muestra sobre el mismo universo, y las partidas específicas no vuelven a entrar al sorteo.

	private List<Object[]> filas(int cantidad) {
		List<Object[]> filas = new java.util.ArrayList<>();
		for (int i = 1; i <= cantidad; i++) {
			filas.add(new Object[] {i, "C%03d".formatted(i), "Cliente " + i, new BigDecimal(i * 100)});
		}
		return filas;
	}

	/** Sortear exige la justificación del tamaño (V75): si el caso no trae una, va una que alcanza. */
	private static final String JUSTIFICACION = "\"justificacion\":\"Tamaño acordado con el gerente del encargo\"";

	private void configurar(Escenario e, String parametros) throws Exception {
		String todos = parametros.contains("\"justificacion\"")
				? parametros
				: (parametros.isEmpty() ? JUSTIFICACION : parametros + "," + JUSTIFICACION);
		mockMvc.perform(put("/api/v1/muestreos/" + e.muestreoId())
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"Cuentas por cobrar\"," + todos + "}"))
				.andExpect(status().isOk());
	}

	private org.springframework.test.web.servlet.ResultActions ejecutar(Escenario e) throws Exception {
		return mockMvc.perform(post("/api/v1/muestreos/" + e.muestreoId() + "/ejecutar").header("Authorization", "Bearer " + e.token()));
	}

	/** Los números de registro que salieron sorteados. */
	private List<Integer> sortear(Escenario e) throws Exception {
		String cuerpo = ejecutar(e).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		return JsonPath.read(cuerpo, "$.elementos[?(@.tipo == 'ALEATORIO')].posicion");
	}

	private void marcarEspecificas(Escenario e, int... posiciones) throws Exception {
		List<Long> ids = poblacionElementoRepository.findByMuestreoIdOrderByPosicion(e.muestreoId()).stream()
				.filter(p -> java.util.Arrays.stream(posiciones).anyMatch(x -> x == p.getPosicion()))
				.map(PoblacionElemento::getId)
				.toList();
		mockMvc.perform(post("/api/v1/muestreos/" + e.muestreoId() + "/partidas-especificas")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"poblacionElementoIds\":" + ids + "}"))
				.andExpect(status().isNoContent());
	}

	// El núcleo del pedido: con la misma semilla, sobre la misma población, sale exactamente la misma muestra. Con
	// otra semilla, otra; y volviendo a la primera, la primera otra vez.
	@Test
	void conLaMismaSemillaSaleLaMismaMuestra() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(40));
		configurar(e, "\"tamanoMuestra\":6,\"semilla\":12345");

		List<Integer> primera = sortear(e);
		assertThat(primera).hasSize(6).isSorted().doesNotHaveDuplicates();
		assertThat(sortear(e)).isEqualTo(primera);

		configurar(e, "\"tamanoMuestra\":6,\"semilla\":999");
		assertThat(sortear(e)).isNotEqualTo(primera);

		configurar(e, "\"tamanoMuestra\":6,\"semilla\":12345");
		assertThat(sortear(e)).isEqualTo(primera);
	}

	// Sin semilla, el sistema genera una y la guarda: es lo que después permite reproducir el sorteo.
	@Test
	void sinSemillaSeGeneraUnaYQuedaGuardada() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(10));
		configurar(e, "\"tamanoMuestra\":3");

		String cuerpo = ejecutar(e).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		Number semilla = JsonPath.read(cuerpo, "$.semilla");
		assertThat(semilla).isNotNull();
		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId()).header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.semilla").value(semilla.longValue()))
				.andExpect(jsonPath("$.ejecutadoEn").isNotEmpty())
				.andExpect(jsonPath("$.elementosSorteados").value(3));

		// En la bitácora del proyecto (V59): la población importada y el sorteo, con su semilla. El Excel de la
		// población no aparece además como «archivo subido»: ya lo dice «población importada».
		mockMvc.perform(get("/api/v1/proyectos/" + e.proyectoId() + "/actividad").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.content[0].tipo").value("MUESTRA_SORTEADA"))
				.andExpect(jsonPath("$.content[0].detalle.tamano").value(3))
				.andExpect(jsonPath("$.content[0].detalle.semilla").value(semilla.longValue()))
				.andExpect(jsonPath("$.content[1].tipo").value("POBLACION_IMPORTADA"))
				.andExpect(jsonPath("$.content[1].detalle.registros").value(10))
				.andExpect(jsonPath("$.content[?(@.tipo == 'ARCHIVO_SUBIDO')]").isEmpty());
	}

	// "Siempre que esos mismos ítems no vuelvan a ser tomados en cuenta en la muestra": las partidas específicas
	// van enteras a la muestra y no entran al sorteo.
	@Test
	void lasPartidasEspecificasNoEntranAlSorteo() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(10));
		marcarEspecificas(e, 2, 5, 9);
		configurar(e, "\"tamanoMuestra\":7,\"semilla\":1");

		String cuerpo = ejecutar(e).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		List<Integer> especificas = JsonPath.read(cuerpo, "$.elementos[?(@.tipo == 'PARTIDA_ESPECIFICA')].posicion");
		List<Integer> sorteados = JsonPath.read(cuerpo, "$.elementos[?(@.tipo == 'ALEATORIO')].posicion");
		assertThat(especificas).containsExactly(2, 5, 9);
		// Quedaban siete que podían salir y se pidieron siete: salen todos, y ninguna partida específica.
		assertThat(sorteados).containsExactly(1, 3, 4, 6, 7, 8, 10);

		configurar(e, "\"tamanoMuestra\":8,\"semilla\":1");
		ejecutar(e)
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("en el rango hay 7")));
	}

	// El rango de registros de IDEA: solo salen registros entre el inicial y el final.
	@Test
	void elRangoLimitaLosRegistrosQuePuedenSalir() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(20));
		configurar(e, "\"tamanoMuestra\":4,\"semilla\":7,\"registroDesde\":5,\"registroHasta\":8");
		assertThat(sortear(e)).containsExactly(5, 6, 7, 8);
	}

	// Con duplicados, un registro puede salir más de una vez; sin duplicados, no se piden más de los que hay.
	@Test
	void conDuplicadosUnRegistroPuedeSalirMasDeUnaVez() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(2));
		configurar(e, "\"tamanoMuestra\":10,\"semilla\":3");
		ejecutar(e).andExpect(status().isBadRequest());

		configurar(e, "\"tamanoMuestra\":10,\"semilla\":3,\"permitirDuplicados\":true");
		assertThat(sortear(e)).hasSize(10).containsOnly(1, 2);
	}

	// Cambiar un parámetro del sorteo deja sin efecto la muestra; cambiar solo la ficha o el nombre, no.
	@Test
	void cambiarUnParametroDejaSinEfectoElSorteoPeroLaFichaNo() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(10));
		configurar(e, "\"tamanoMuestra\":3,\"semilla\":5");
		sortear(e);

		configurar(e, "\"tamanoMuestra\":3,\"semilla\":5,\"cuentaExaminada\":\"Cuentas por cobrar comerciales\"");
		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/resultado").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.ejecutadoEn").isNotEmpty())
				.andExpect(jsonPath("$.elementos.length()").value(3));

		configurar(e, "\"tamanoMuestra\":4,\"semilla\":5");
		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/resultado").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.ejecutadoEn").value(org.hamcrest.Matchers.nullValue()))
				.andExpect(jsonPath("$.elementos.length()").value(0));
	}

	// Marcar partidas o volver a importar cambia los registros que pueden salir: la muestra queda sin efecto.
	@Test
	void marcarPartidasOReimportarDejaSinEfectoElSorteo() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(10));
		configurar(e, "\"tamanoMuestra\":3,\"semilla\":5");
		sortear(e);
		marcarEspecificas(e, 1);
		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId()).header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.ejecutadoEn").value(org.hamcrest.Matchers.nullValue()))
				.andExpect(jsonPath("$.partidasEspecificas").value(1))
				.andExpect(jsonPath("$.registrosElegibles").value(9));

		sortear(e);
		subirPoblacion(e, filas(5));
		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId()).header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.ejecutadoEn").value(org.hamcrest.Matchers.nullValue()))
				.andExpect(jsonPath("$.partidasEspecificas").value(0))
				// La semilla y el tamaño son parámetros: se conservan.
				.andExpect(jsonPath("$.semilla").value(5))
				.andExpect(jsonPath("$.tamanoMuestra").value(3));
	}

	// --- Sorteo de prueba (B6 del Dr. Mendoza, V47) -------------------------------------------------------------------
	// Una semilla principal por muestreo (la de la muestra) y una de prueba que se guarda y la siguiente reemplaza, sin
	// tocar nunca la muestra.

	private org.springframework.test.web.servlet.ResultActions probar(Escenario e, String cuerpo) throws Exception {
		var pedido = post("/api/v1/muestreos/" + e.muestreoId() + "/prueba").header("Authorization", "Bearer " + e.token());
		if (cuerpo != null) {
			pedido = pedido.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
		}
		return mockMvc.perform(pedido);
	}

	private String version(Escenario e) throws Exception {
		String cuerpo = mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId()).header("Authorization", "Bearer " + e.token()))
				.andReturn()
				.getResponse()
				.getContentAsString();
		return JsonPath.read(cuerpo, "$.version");
	}

	/** Lo que el método IDEA promete: con la semilla principal, la prueba da exactamente la misma muestra. */
	@Test
	void unaPruebaConLaSemillaPrincipalReproduceLaMuestraEntera() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(40));
		configurar(e, "\"tamanoMuestra\":6,\"semilla\":12345");
		List<Integer> muestra = sortear(e);

		String cuerpo = probar(e, "{\"semilla\":12345}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.mismaSemilla").value(true))
				.andExpect(jsonPath("$.coincidenConLaMuestra").value(6))
				.andExpect(jsonPath("$.sorteadosEnLaMuestra").value(6))
				.andReturn()
				.getResponse()
				.getContentAsString();
		List<Integer> prueba = JsonPath.read(cuerpo, "$.elementos[*].posicion");
		assertThat(prueba).isEqualTo(muestra);
	}

	/** Con otra semilla sale otra selección, y la muestra, su semilla, su fecha y la versión del muestreo no cambian. */
	@Test
	void unaPruebaConOtraSemillaNoTocaLaMuestraNiLaVersion() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(40));
		configurar(e, "\"tamanoMuestra\":6,\"semilla\":12345");
		List<Integer> muestra = sortear(e);
		String antes = mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId()).header("Authorization", "Bearer " + e.token()))
				.andReturn()
				.getResponse()
				.getContentAsString();

		String cuerpo = probar(e, "{\"semilla\":999}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.semilla").value(999))
				.andExpect(jsonPath("$.semillaPrincipal").value(12345))
				.andExpect(jsonPath("$.mismaSemilla").value(false))
				.andReturn()
				.getResponse()
				.getContentAsString();
		assertThat(JsonPath.<List<Integer>>read(cuerpo, "$.elementos[*].posicion")).hasSize(6).isNotEqualTo(muestra);

		String despues = mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId()).header("Authorization", "Bearer " + e.token()))
				.andReturn()
				.getResponse()
				.getContentAsString();
		assertThat(JsonPath.<String>read(despues, "$.version")).isEqualTo(JsonPath.<String>read(antes, "$.version"));
		assertThat(JsonPath.<Object>read(despues, "$.semilla")).isEqualTo(12345);
		assertThat(JsonPath.<String>read(despues, "$.ejecutadoEn")).isEqualTo(JsonPath.<String>read(antes, "$.ejecutadoEn"));
		String resultado = mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/resultado")
						.header("Authorization", "Bearer " + e.token()))
				.andReturn()
				.getResponse()
				.getContentAsString();
		assertThat(JsonPath.<List<Integer>>read(resultado, "$.elementos[?(@.tipo == 'ALEATORIO')].posicion")).isEqualTo(muestra);
		// Y la configuración se sigue guardando con la versión que se tenía antes de probar: nada de «Conflicto de edición».
		mockMvc.perform(put("/api/v1/muestreos/" + e.muestreoId())
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"Cuentas por cobrar\",\"tamanoMuestra\":6,\"semilla\":12345,\"version\":\""
								+ JsonPath.read(antes, "$.version") + "\"}"))
				.andExpect(status().isOk());
	}

	/** Se guarda una sola prueba por muestreo: la siguiente reemplaza a la anterior. Sin semilla, se genera una. */
	@Test
	void laSiguientePruebaReemplazaALaAnteriorYSinSemillaSeGeneraUna() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(20));
		configurar(e, "\"tamanoMuestra\":4");
		probar(e, "{\"semilla\":7}").andExpect(status().isOk());
		String cuerpo = probar(e, null).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		Object semilla = JsonPath.read(cuerpo, "$.semilla");
		assertThat(semilla).isNotNull().isNotEqualTo(7);

		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/prueba").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.semilla").value(semilla))
				.andExpect(jsonPath("$.elementos.length()").value(4))
				// Sin muestra todavía: no hay con qué comparar.
				.andExpect(jsonPath("$.coincidenConLaMuestra").value(org.hamcrest.Matchers.nullValue()));
		assertThat(jdbcTemplate.queryForObject(
						"SELECT COUNT(*) FROM muestreo_prueba WHERE muestreo_id = ?", Long.class, e.muestreoId()))
				.isEqualTo(1L);
	}

	/** La prueba usa los mismos parámetros que la muestra: si cambian, queda sin efecto como la muestra. */
	@Test
	void cambiarUnParametroDejaSinEfectoLaPrueba() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(10));
		configurar(e, "\"tamanoMuestra\":3,\"semilla\":5");
		probar(e, "{\"semilla\":8}").andExpect(status().isOk());
		configurar(e, "\"tamanoMuestra\":4,\"semilla\":5");
		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/prueba").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.ejecutadoEn").value(org.hamcrest.Matchers.nullValue()))
				.andExpect(jsonPath("$.elementos.length()").value(0));
	}

	/** Las partidas específicas tampoco entran al sorteo de prueba. */
	@Test
	void lasPartidasEspecificasNoEntranALaPrueba() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(10));
		configurar(e, "\"tamanoMuestra\":8,\"semilla\":3");
		marcarEspecificas(e, 2, 5);
		String cuerpo = probar(e, "{\"semilla\":44}")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.partidasEspecificas").value(2))
				.andReturn()
				.getResponse()
				.getContentAsString();
		assertThat(JsonPath.<List<Integer>>read(cuerpo, "$.elementos[*].posicion")).hasSize(8).doesNotContain(2, 5);
	}

	/** Mismas validaciones que el sorteo; y en una sub-fase revisada no se escribe, tampoco una prueba. */
	@Test
	void laPruebaValidaComoElSorteoYNoSeHaceEnUnaSubFaseRevisada() throws Exception {
		Escenario e = armarEscenario();
		probar(e, null).andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value(containsString("importar la población")));
		subirPoblacion(e, filas(5));
		probar(e, null).andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value(containsString("tamaño")));
		probar(e, "{\"semilla\":-1}").andExpect(status().isBadRequest());

		configurar(e, "\"tamanoMuestra\":2");
		var fase = faseRepository.findById(e.faseId()).orElseThrow();
		fase.setEstado(bo.edu.ucb.saducb.modules.fase.entity.EstadoFase.REVISADO);
		faseRepository.save(fase);
		probar(e, "{\"semilla\":1}").andExpect(status().isConflict());
	}

	/** La intersección cuenta repeticiones: con duplicados, un registro que sale dos veces en las dos cuenta dos. */
	@Test
	void lasCoincidenciasCuentanRepeticiones() {
		assertThat(bo.edu.ucb.saducb.modules.muestreo.service.MuestreoService.coincidencias(
						List.of(3, 3, 5, 9), List.of(3, 5, 5, 7)))
				.isEqualTo(2);
		assertThat(bo.edu.ucb.saducb.modules.muestreo.service.MuestreoService.coincidencias(
						List.of(3, 3), List.of(3, 3)))
				.isEqualTo(2);
	}

	@Test
	void ejecutarSinPoblacionOSinTamanoRechaza400() throws Exception {
		Escenario e = armarEscenario();
		ejecutar(e).andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value(containsString("importar la población")));
		subirPoblacion(e, filas(3));
		ejecutar(e).andExpect(status().isBadRequest()).andExpect(jsonPath("$.detail").value(containsString("tamaño")));
	}

	// --- Justificación del tamaño e historial de sorteos (V75, sugerencia del tribunal, 2026-12-10) ------------------

	// Antes de sortear, el estudiante explica por qué eligió ese tamaño. Guardar sin ella sigue permitido; sortear, no.
	@Test
	void sortearSinJustificarElTamanoRechaza400() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(10));
		configurar(e, "\"tamanoMuestra\":3,\"semilla\":1,\"justificacion\":null");
		ejecutar(e).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.detail").value(containsString("por qué elegiste ese tamaño")));
		configurar(e, "\"tamanoMuestra\":3,\"semilla\":1,\"justificacion\":\"   Porque sí.   \"");
		ejecutar(e).andExpect(status().isBadRequest());
		configurar(e, "\"tamanoMuestra\":3,\"semilla\":1");
		ejecutar(e).andExpect(status().isOk());
	}

	// Cada sorteo, válido o de prueba, queda en el historial con sus parámetros de entonces, quién lo hizo y la
	// justificación: volver a sortear o cambiar un parámetro no borra los anteriores. El vigente es el último «Sortear».
	@Test
	void todosLosSorteosQuedanEnElHistorial() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(20));
		marcarEspecificas(e, 4);
		configurar(e, "\"tamanoMuestra\":3,\"semilla\":11");
		List<Integer> primera = sortear(e);
		mockMvc.perform(post("/api/v1/muestreos/" + e.muestreoId() + "/prueba")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"semilla\":22}"))
				.andExpect(status().isOk());
		configurar(e, "\"tamanoMuestra\":5,\"semilla\":33,\"registroDesde\":2,\"registroHasta\":15,"
				+ "\"justificacion\":\"Se amplió la muestra porque el riesgo de la cuenta subió a alto\"");
		sortear(e);

		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/sorteos").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(3))
				.andExpect(jsonPath("$[0].tipo").value("MUESTRA"))
				.andExpect(jsonPath("$[0].vigente").value(true))
				.andExpect(jsonPath("$[0].semilla").value(33))
				.andExpect(jsonPath("$[0].tamanoMuestra").value(5))
				.andExpect(jsonPath("$[0].registroDesde").value(2))
				.andExpect(jsonPath("$[0].registroHasta").value(15))
				.andExpect(jsonPath("$[0].justificacion").value("Se amplió la muestra porque el riesgo de la cuenta subió a alto"))
				.andExpect(jsonPath("$[0].usuarioNombre").isNotEmpty())
				.andExpect(jsonPath("$[1].tipo").value("PRUEBA"))
				.andExpect(jsonPath("$[1].vigente").value(false))
				.andExpect(jsonPath("$[1].semilla").value(22))
				.andExpect(jsonPath("$[2].tipo").value("MUESTRA"))
				.andExpect(jsonPath("$[2].vigente").value(false))
				.andExpect(jsonPath("$[2].semilla").value(11))
				.andExpect(jsonPath("$[2].tamanoMuestra").value(3))
				.andExpect(jsonPath("$[2].registroDesde").value(1))
				.andExpect(jsonPath("$[2].registroHasta").value(20))
				.andExpect(jsonPath("$[2].partidasEspecificas").value(1))
				.andExpect(jsonPath("$[2].registrosPoblacion").value(20))
				.andExpect(jsonPath("$[2].justificacion").value("Tamaño acordado con el gerente del encargo"))
				.andExpect(jsonPath("$[2].posiciones").value(org.hamcrest.Matchers.contains(primera.toArray())));

		// Cambiar un parámetro deja sin efecto la muestra: el historial sigue entero, pero ya ninguno es el vigente.
		configurar(e, "\"tamanoMuestra\":4,\"semilla\":33");
		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/sorteos").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.length()").value(3))
				.andExpect(jsonPath("$[?(@.vigente == true)]").isEmpty());

		String ajeno = token(crearUsuario().getEmail());
		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/sorteos").header("Authorization", "Bearer " + ajeno))
				.andExpect(status().isForbidden());
	}

	@Test
	void unRegistroInicialMayorQueElFinalRechaza400() throws Exception {
		Escenario e = armarEscenario();
		mockMvc.perform(put("/api/v1/muestreos/" + e.muestreoId())
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"X\",\"registroDesde\":9,\"registroHasta\":3}"))
				.andExpect(status().isBadRequest());
	}

	// Varios muestreos en la sub-fase, uno por población, cada uno con lo suyo (pedido de auditoría).
	@Test
	void variosMuestreosPorSubFaseConSuPropiaPoblacion() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(10));
		String creado = mockMvc.perform(post("/api/v1/fases/" + e.faseId() + "/muestreos")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"Inventarios\"}"))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		Long inventarios = ((Number) JsonPath.read(creado, "$.id")).longValue();

		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/muestreos").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].nombre").value("Cuentas por cobrar"))
				.andExpect(jsonPath("$[0].totalRegistrosPoblacion").value(10))
				.andExpect(jsonPath("$[1].nombre").value("Inventarios"))
				.andExpect(jsonPath("$[1].totalRegistrosPoblacion").value(org.hamcrest.Matchers.nullValue()));

		mockMvc.perform(delete("/api/v1/muestreos/" + inventarios).header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isNoContent());
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/muestreos").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.length()").value(1));
	}

	// Las observaciones: un resumen para la pantalla y el detalle en un .txt (pedido de auditoría). La regla de
	// materialidad usa la de 4.1.
	@Test
	void lasObservacionesSeResumenYSeDescarganEnTxt() throws Exception {
		Escenario e = armarEscenario();
		Long fase41 = faseRepository.findByProyectoIdOrderByOrden(e.proyectoId()).get(6).getId();
		mockMvc.perform(put("/api/v1/fases/" + fase41 + "/materialidad")
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"empresaPie\":false,\"valorDesempenoRedondeado\":100.00}"))
				.andExpect(status().isOk());
		mockMvc.perform(multipart("/api/v1/muestreos/" + e.muestreoId() + "/poblacion")
						.file(new MockMultipartFile("archivo", "beba.xlsx", MIME_XLSX, construirPlanillaReal()))
						.param("filaHeader", "1")
						.param("colNumeroFila", "0")
						.param("colCliente", "1")
						.param("colSaldo", "2")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isCreated());

		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/observaciones").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.materialidadEjecucion").value(100.00))
				.andExpect(jsonPath("$.registros").value(5))
				// 120.97 y 123.50 superan los 100 de 4.1
				.andExpect(jsonPath("$.grupos[?(@.clave == 'SOBRE_MATERIALIDAD')].cantidad").value(2))
				.andExpect(jsonPath("$.grupos[?(@.clave == 'SIN_SALDO')].cantidad").value(1))
				.andExpect(jsonPath("$.grupos[?(@.clave == 'NEGATIVO')].cantidad").value(2));

		String texto = mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/observaciones.txt")
						.header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header()
						.string("Content-Disposition", containsString("attachment")))
				.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
		assertThat(texto)
				.contains("OBSERVACIONES SOBRE LA POBLACIÓN")
				.contains("Muestreo:  Cuentas por cobrar")
				// La columna del Excel se llama «Saldo»: el título usa su nombre (V42).
				.contains("Registros sin «Saldo» (1)")
				.contains("Comextro")
				.contains("Bs 100,00");
	}

	@Test
	void unAjenoAlProyectoNoVeNiTocaElMuestreo() throws Exception {
		Escenario e = armarEscenario();
		String ajeno = token(crearUsuario().getEmail());
		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId()).header("Authorization", "Bearer " + ajeno))
				.andExpect(status().isForbidden());
		mockMvc.perform(get("/api/v1/fases/" + e.faseId() + "/muestreos").header("Authorization", "Bearer " + ajeno))
				.andExpect(status().isForbidden());
		mockMvc.perform(post("/api/v1/muestreos/" + e.muestreoId() + "/ejecutar").header("Authorization", "Bearer " + ajeno))
				.andExpect(status().isForbidden());
	}

	@Test
	void laFichaSeGuardaYUnaVersionDesactualizadaDa409() throws Exception {
		Escenario e = armarEscenario();
		String cuerpo = mockMvc.perform(put("/api/v1/muestreos/" + e.muestreoId())
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"Cartera\",\"cuentaExaminada\":\"Cuentas por cobrar\",\"objetivoPrueba\":\"Existencia\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nombre").value("Cartera"))
				.andExpect(jsonPath("$.cuentaExaminada").value("Cuentas por cobrar"))
				.andReturn().getResponse().getContentAsString();
		String version = JsonPath.read(cuerpo, "$.version");

		mockMvc.perform(put("/api/v1/muestreos/" + e.muestreoId())
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"Cartera\",\"version\":\"%s\"}".formatted(version)))
				.andExpect(status().isOk());
		mockMvc.perform(put("/api/v1/muestreos/" + e.muestreoId())
						.header("Authorization", "Bearer " + e.token())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"nombre\":\"Otro\",\"version\":\"%s\"}".formatted(version)))
				.andExpect(status().isConflict());
	}

	// --- Resultado en Excel (pedido de auditoría, 2026-09-30) ----------------------------------------------

	/** Se pide como lo pide el frontend: con `Accept: application/json`, que es lo que manda su cliente HTTP. */
	private XSSFWorkbook descargarResultado(Escenario e) throws Exception {
		byte[] xlsx = mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/resultado.xlsx")
						.header("Authorization", "Bearer " + e.token())
						.accept(MediaType.APPLICATION_JSON))
				.andExpect(status().isOk())
				.andExpect(header().string("Content-Type", containsString("spreadsheetml.sheet")))
				.andExpect(header().string("Content-Disposition", containsString("Muestreo - Cuentas por cobrar.xlsx")))
				.andReturn()
				.getResponse()
				.getContentAsByteArray();
		return new XSSFWorkbook(new java.io.ByteArrayInputStream(xlsx));
	}

	private static int columna(Row cabecera, String titulo) {
		for (org.apache.poi.ss.usermodel.Cell c : cabecera) {
			if (titulo.equals(c.getStringCellValue())) {
				return c.getColumnIndex();
			}
		}
		throw new AssertionError("No hay una columna «" + titulo + "»");
	}

	private static int filaQueEmpiezaCon(Sheet hoja, String texto) {
		for (Row r : hoja) {
			org.apache.poi.ss.usermodel.Cell c = r.getCell(0);
			if (c != null && c.getCellType() == org.apache.poi.ss.usermodel.CellType.STRING
					&& c.getStringCellValue().equals(texto)) {
				return r.getRowNum();
			}
		}
		throw new AssertionError("No hay una fila que empiece con «" + texto + "»");
	}

	// El resultado se descarga en Excel: la muestra (partidas específicas y sorteados, con sus saldos como números y el
	// total), la ficha de la prueba y la población entera con los de la muestra marcados.
	@Test
	void elResultadoSeDescargaEnExcel() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(30));
		marcarEspecificas(e, 3, 7);
		configurar(e, "\"tamanoMuestra\":5,\"semilla\":20260930");
		List<Integer> sorteados = sortear(e);

		try (XSSFWorkbook libro = descargarResultado(e)) {
			assertThat(List.of(libro.getSheetName(0), libro.getSheetName(1), libro.getSheetName(2)))
					.containsExactly("Muestra", "Ficha de la prueba", "Población");

			Sheet muestra = libro.getSheet("Muestra");
			assertThat(muestra.getRow(filaQueEmpiezaCon(muestra, "Semilla")).getCell(2).getStringCellValue())
					.isEqualTo("20260930");
			int cabecera = filaQueEmpiezaCon(muestra, "N°");
			// Desde V42 la tabla trae las columnas del Excel de la población, después de N°, Tipo y Reg.
			int colSaldo = columna(muestra.getRow(cabecera), "Saldo");
			List<Integer> posiciones = new ArrayList<>();
			double suma = 0;
			for (int i = 1; i <= 7; i++) {
				Row r = muestra.getRow(cabecera + i);
				int posicion = (int) r.getCell(2).getNumericCellValue();
				posiciones.add(posicion);
				// El saldo es un número (posición × 100 en la población de prueba), no un texto.
				assertThat(r.getCell(colSaldo).getNumericCellValue()).isEqualTo(posicion * 100.0);
				suma += r.getCell(colSaldo).getNumericCellValue();
			}
			assertThat(posiciones.subList(0, 2)).containsExactly(3, 7);
			assertThat(posiciones.subList(2, 7)).isEqualTo(sorteados);
			assertThat(muestra.getRow(cabecera + 8).getCell(colSaldo).getNumericCellValue()).isEqualTo(suma);

			Sheet poblacion = libro.getSheet("Población");
			assertThat(poblacion.getLastRowNum()).isEqualTo(31); // cabecera + 30 registros + total
			long marcados = java.util.stream.IntStream.rangeClosed(1, 30)
					.filter(i -> !poblacion.getRow(i).getCell(columna(poblacion.getRow(0), "En la muestra")).getStringCellValue().isEmpty())
					.count();
			assertThat(marcados).isEqualTo(7);
		}
	}

	// Sin sorteo no hay resultado que descargar.
	@Test
	void sinSorteoNoHayExcelDelResultado() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(5));
		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/resultado.xlsx")
						.header("Authorization", "Bearer " + e.token())
						.accept(MediaType.APPLICATION_JSON))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Sin sorteo"));
	}

	// El .txt de observaciones también se pide con el Accept del frontend. Con `produces` en el endpoint respondía 500:
	// andaba con curl, no desde el botón.
	@Test
	void lasObservacionesSeDescarganConElAcceptDelFrontend() throws Exception {
		Escenario e = armarEscenario();
		subirPoblacion(e, filas(5));
		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/observaciones.txt")
						.header("Authorization", "Bearer " + e.token())
						.accept(MediaType.APPLICATION_JSON))
				.andExpect(status().isOk())
				.andExpect(header().string("Content-Type", containsString("text/plain")));
	}

	// --- Poblaciones de cualquier tipo (V42, 2026-10-01) ---------------------------------------------------

	/** Un inventario: código, artículo, cantidad, costo unitario y valor total, con encabezado en la fila 1. */
	private byte[] construirInventario(List<Object[]> filas, boolean conValor) throws IOException {
		try (XSSFWorkbook workbook = new XSSFWorkbook()) {
			Sheet sheet = workbook.createSheet("Inventario");
			Row header = sheet.createRow(0);
			String[] titulos = conValor
					? new String[] {"Código", "Artículo", "Cantidad", "Costo unitario", "Valor total"}
					: new String[] {"Código", "Artículo", "Cantidad"};
			for (int c = 0; c < titulos.length; c++) {
				header.createCell(c).setCellValue(titulos[c]);
			}
			int i = 1;
			for (Object[] f : filas) {
				Row r = sheet.createRow(i++);
				r.createCell(0).setCellValue((String) f[0]);
				r.createCell(1).setCellValue((String) f[1]);
				r.createCell(2).setCellValue(((Number) f[2]).doubleValue());
				if (conValor) {
					r.createCell(3).setCellValue(((Number) f[3]).doubleValue());
					r.createCell(4).setCellValue(((Number) f[2]).doubleValue() * ((Number) f[3]).doubleValue());
				}
			}
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			workbook.write(out);
			return out.toByteArray();
		}
	}

	private void importarInventario(Escenario e, byte[] excel, boolean conValor) throws Exception {
		var pedido = multipart("/api/v1/muestreos/" + e.muestreoId() + "/poblacion")
				.file(new MockMultipartFile("archivo", "inventario.xlsx", MIME_XLSX, excel))
				.param("filaHeader", "1")
				.param("colCodigo", "0")
				.param("colCliente", "1")
				.header("Authorization", "Bearer " + e.token());
		if (conValor) {
			pedido.param("colSaldo", "4");
		}
		mockMvc.perform(pedido).andExpect(status().isCreated());
	}

	// Un inventario no es una cartera: se guardan todas sus columnas, con sus nombres, y lo que el sistema decía
	// «cliente» y «saldo» se dice como en el Excel.
	@Test
	void unaPoblacionDeOtroTipoGuardaSusColumnasYLasUsaConSuNombre() throws Exception {
		Escenario e = armarEscenario();
		importarInventario(e, construirInventario(List.of(
				new Object[] {"INV-1", "Tornillos", 12, 2.5},
				new Object[] {"INV-2", "Tuercas", 0, 1},
				new Object[] {"INV-3", "Arandelas", 4, 3}), true), true);

		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/poblacion").header("Authorization", "Bearer " + e.token()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.columnas[3]").value("Costo unitario"))
				.andExpect(jsonPath("$.etiquetas.importe").value("Valor total"))
				.andExpect(jsonPath("$.etiquetas.descripcion").value("Artículo"))
				.andExpect(jsonPath("$.etiquetas.numero").doesNotExist())
				.andExpect(jsonPath("$.elementos[0].datos[1]").value("Tornillos"))
				.andExpect(jsonPath("$.elementos[0].datos[4]").value(30));

		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/observaciones").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.grupos[?(@.clave == 'CERO')].titulo").value("«Valor total» en cero"));

		configurar(e, "\"tamanoMuestra\":2,\"semilla\":7");
		ejecutar(e).andExpect(status().isOk()).andExpect(jsonPath("$.elementos[0].datos").isArray())
				.andExpect(jsonPath("$.etiquetas.importe").value("Valor total"));

		try (XSSFWorkbook libro = new XSSFWorkbook(new java.io.ByteArrayInputStream(mockMvc.perform(
						get("/api/v1/muestreos/" + e.muestreoId() + "/resultado.xlsx").header("Authorization", "Bearer " + e.token()))
				.andReturn().getResponse().getContentAsByteArray()))) {
			Sheet muestra = libro.getSheet("Muestra");
			Row cabecera = muestra.getRow(filaQueEmpiezaCon(muestra, "N°"));
			assertThat(cabecera.getCell(6).getStringCellValue()).isEqualTo("Costo unitario");
			assertThat(cabecera.getCell(7).getStringCellValue()).isEqualTo("Valor total");
		}
	}

	// Sin columna de monto (un muestreo de atributos) las observaciones de monto no se aplican: marcaban todos los
	// registros como «sin saldo».
	@Test
	void sinColumnaDeImporteNoHayObservacionesDeMonto() throws Exception {
		Escenario e = armarEscenario();
		importarInventario(e, construirInventario(List.<Object[]>of(new Object[] {"C-1", "Contrato", 1}), false), false);

		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/observaciones").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.grupos[*].clave").value(org.hamcrest.Matchers.contains("CODIGO_REPETIDO")));
	}

	// Dos filas idénticas del Excel son dos registros, cada uno con su número.
	@Test
	void dosFilasIdenticasSonDosRegistros() throws Exception {
		Escenario e = armarEscenario();
		importarInventario(e, construirInventario(List.of(
				new Object[] {"INV-1", "Tornillos", 12, 2.5},
				new Object[] {"INV-1", "Tornillos", 12, 2.5}), true), true);

		mockMvc.perform(get("/api/v1/muestreos/" + e.muestreoId() + "/poblacion").header("Authorization", "Bearer " + e.token()))
				.andExpect(jsonPath("$.elementos.length()").value(2))
				.andExpect(jsonPath("$.elementos[1].posicion").value(2));
	}
}
