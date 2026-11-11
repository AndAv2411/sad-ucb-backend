package bo.edu.ucb.saducb.modules.mpa.service;

import bo.edu.ucb.saducb.common.NombreComparable;
import bo.edu.ucb.saducb.modules.alcance.entity.AlcanceObjetivo;
import bo.edu.ucb.saducb.modules.alcance.entity.EquipoEncargo;
import bo.edu.ucb.saducb.modules.alcance.entity.TiempoRecurso;
import bo.edu.ucb.saducb.modules.alcance.entity.TipoEntregable;
import bo.edu.ucb.saducb.modules.alcance.service.ObjetivosEspecificos;
import bo.edu.ucb.saducb.modules.asunto.dto.AsuntoClaveResponse;
import bo.edu.ucb.saducb.modules.conocimiento.entity.EntornoExterno;
import bo.edu.ucb.saducb.modules.conocimiento.entity.NaturalezaEntidad;
import bo.edu.ucb.saducb.modules.programa.dto.ProcedimientoResponse;
import bo.edu.ucb.saducb.modules.programa.entity.Asercion;
import bo.edu.ucb.saducb.modules.proyecto.entity.Moneda;
import bo.edu.ucb.saducb.modules.riesgo.entity.Materialidad;
import bo.edu.ucb.saducb.modules.riesgo.entity.MaterialidadEspecifica;
import bo.edu.ucb.saducb.modules.riesgo.entity.NivelRiesgo;
import bo.edu.ucb.saducb.modules.riesgo.entity.Riesgo;
import bo.edu.ucb.saducb.modules.riesgo.service.ModeloRiesgoAuditoria;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.apache.poi.util.Units;
import org.apache.poi.wp.usermodel.HeaderFooterType;
import org.apache.poi.xwpf.usermodel.Document;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFFooter;
import org.apache.poi.xwpf.usermodel.XWPFHeader;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTBorder;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTFonts;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageMar;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageSz;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPBdr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTR;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTRPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSectPr;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTShd;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSimpleField;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTTabStop;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STBorder;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STShd;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STTabJc;
import org.springframework.stereotype.Component;

/**
 * Construye el .docx del borrador del MPA en Java, sin plantilla subida con marcadores — no hay
 * ninguna plantilla real disponible (HANDOFF.md §13), y la estructura del documento se definió
 * analizando dos MPA reales que el usuario proporcionó.
 *
 * <p><b>Identidad visual (2026-09-29).</b> Sigue el <i>Manual de Identidad Corporativa</i> de la U.C.B.: el iso logotipo
 * horizontal en el encabezado (el de la «tarjeta de atención», pág. 27, con su área de seguridad), el azul PANTONE 541
 * para títulos y encabezados de tabla, y el amarillo PANTONE 116 como acento —la franja bajo el título, como la de la
 * hoja membretada de la pág. 28—, nunca como color de texto. El manual pide Fedra Sans para textos; no viene instalada
 * con Windows ni con Word, y si el documento la pidiera Word la cambiaría por otra distinta en cada equipo, así que se
 * usa Calibri, la más cercana entre las que siempre están.
 *
 * <p>Lo que vino de la IA —riesgos de 4.3 y procedimientos de 5.3— lleva la marca «IA» y, debajo de cada tabla, por qué
 * el equipo lo aceptó: el docente lo lee en el documento, no solo en el sistema.
 */
@Component
public class MpaBorradorGenerator {

	private static final String SIN_DATOS = "(pendiente — completar cuando se llene la fase correspondiente)";

	// --- Identidad visual -----------------------------------------------------------------------------------------
	private static final String AZUL = "005289"; // PANTONE 541
	private static final String AZUL_CLARO = "E8F6FB";
	private static final String AMARILLO = "FFCD00"; // PANTONE 116: solo acento, nunca texto
	private static final String AMARILLO_CLARO = "FFFBE6";
	private static final String GRIS_TEXTO = "374656";
	private static final String GRIS_SUAVE = "657789";
	private static final String GRIS_BORDE = "D3DCE5";
	private static final String CEBRA = "F4F7FA";
	// Las bandas del mapa de calor: tonos suaves para que el número se lea impreso en blanco y negro.
	private static final String MAPA_BAJO = "D8F0DC";
	private static final String MAPA_MODERADO = "FFEFB0";
	private static final String MAPA_ALTO = "F6C9C4";
	/** Los cortes de las bandas, para la leyenda: los mismos de {@code ModeloRiesgoAuditoria}. */
	private static final int LIMITE_BAJO = 5;
	private static final int LIMITE_MODERADO = 12;
	private static final String FUENTE = "Calibri";
	private static final double TAMANO = 10.5;
	private static final double TAMANO_TABLA = 9.5;

	/** A4 con márgenes de 2,5 cm a los lados: el ancho de texto que usan las tablas y la tabulación del encabezado. */
	private static final int ANCHO_PAGINA = 11906;
	private static final int MARGEN_LATERAL = 1418;
	private static final int ANCHO_TEXTO = ANCHO_PAGINA - 2 * MARGEN_LATERAL;

	private static final String LOGO = "/mpa/logo-ucb-horizontal.png";
	/** El logo mide 822 × 395 px; en el encabezado va a 1,3 cm de alto, sin deformarlo. */
	private static final double LOGO_ALTO_CM = 1.3;
	private static final double LOGO_ANCHO_CM = LOGO_ALTO_CM * 822 / 395;

	private static final Locale BOLIVIA = Locale.forLanguageTag("es-BO");
	private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
	private static final ZoneId ZONA = ZoneId.of("America/La_Paz");

	public byte[] generar(MpaBorradorDatos datos) {
		XWPFDocument doc = new XWPFDocument();
		try {
			pagina(doc);
			encabezadoYPie(doc);
			portada(doc, datos);
			antecedentes(doc, datos);
			objetivosYAlcance(doc, datos);
			equipoDeTrabajo(doc, datos);
			presupuestoYRecursos(doc, datos);
			materialidad(doc, datos);
			valoracionDeRiesgo(doc, datos);
			asuntosClave(doc, datos);
			programaDeAuditoria(doc, datos);
			controlInterno(doc, datos);
			origenYMetodologia(doc);
			normasAplicables(doc, datos);
			honorariosYFacturacion(doc);
			aprobacion(doc);

			ByteArrayOutputStream out = new ByteArrayOutputStream();
			doc.write(out);
			return out.toByteArray();
		} catch (IOException ex) {
			throw new UncheckedIOException("No se pudo generar el borrador del MPA", ex);
		} finally {
			try {
				doc.close();
			} catch (IOException ignored) {
				// nada que hacer si falla el cierre de un documento que ya se escribió (o falló antes)
			}
		}
	}

	// --- Página, encabezado y pie ---------------------------------------------------------------------------------

	private void pagina(XWPFDocument doc) {
		CTFonts fuentes = CTFonts.Factory.newInstance();
		fuentes.setAscii(FUENTE);
		fuentes.setHAnsi(FUENTE);
		fuentes.setCs(FUENTE);
		doc.createStyles().setDefaultFonts(fuentes);

		CTSectPr seccion = doc.getDocument().getBody().isSetSectPr()
				? doc.getDocument().getBody().getSectPr()
				: doc.getDocument().getBody().addNewSectPr();
		CTPageSz tamano = seccion.isSetPgSz() ? seccion.getPgSz() : seccion.addNewPgSz();
		tamano.setW(BigInteger.valueOf(ANCHO_PAGINA));
		tamano.setH(BigInteger.valueOf(16838));
		CTPageMar margenes = seccion.isSetPgMar() ? seccion.getPgMar() : seccion.addNewPgMar();
		margenes.setTop(BigInteger.valueOf(1701));
		margenes.setBottom(BigInteger.valueOf(1418));
		margenes.setLeft(BigInteger.valueOf(MARGEN_LATERAL));
		margenes.setRight(BigInteger.valueOf(MARGEN_LATERAL));
		margenes.setHeader(BigInteger.valueOf(567));
		margenes.setFooter(BigInteger.valueOf(567));
	}

	/**
	 * Encabezado: el iso logotipo a la izquierda y el nombre del documento a la derecha, sobre una línea amarilla. Pie:
	 * la institución y el número de página. Como en la hoja membretada del manual, el logo va arriba y los datos abajo.
	 */
	private void encabezadoYPie(XWPFDocument doc) throws IOException {
		XWPFHeader encabezado = doc.createHeader(HeaderFooterType.DEFAULT);
		XWPFParagraph p = encabezado.createParagraph();
		tabulacionDerecha(p, ANCHO_TEXTO);
		borde(p, false, AMARILLO, 12, 4);
		try (InputStream logo = MpaBorradorGenerator.class.getResourceAsStream(LOGO)) {
			if (logo != null) {
				try {
					p.createRun().addPicture(logo, Document.PICTURE_TYPE_PNG, "logo-ucb.png",
							Units.toEMU(LOGO_ANCHO_CM * Units.EMU_PER_CENTIMETER / Units.EMU_PER_POINT),
							Units.toEMU(LOGO_ALTO_CM * Units.EMU_PER_CENTIMETER / Units.EMU_PER_POINT));
				} catch (org.apache.poi.openxml4j.exceptions.InvalidFormatException ex) {
					throw new IOException("El logo del encabezado no es una imagen válida", ex);
				}
			}
		}
		XWPFRun tab = p.createRun();
		tab.addTab();
		XWPFRun nombre = run(p, "Memorando de Planificación de Auditoría · Borrador", 8.5);
		nombre.setColor(GRIS_SUAVE);

		XWPFFooter pie = doc.createFooter(HeaderFooterType.DEFAULT);
		XWPFParagraph institucion = pie.createParagraph();
		institucion.setAlignment(ParagraphAlignment.CENTER);
		borde(institucion, true, AZUL, 4, 4);
		XWPFRun texto = run(institucion, "Universidad Católica Boliviana «San Pablo» · SAD-UCB, Sistema de Auditoría Digital", 8);
		texto.setColor(AZUL);

		XWPFParagraph numero = pie.createParagraph();
		numero.setAlignment(ParagraphAlignment.CENTER);
		run(numero, "Página ", 8).setColor(GRIS_SUAVE);
		campo(numero, "PAGE", "1");
		run(numero, " de ", 8).setColor(GRIS_SUAVE);
		campo(numero, "NUMPAGES", "1");
	}

	// --- Portada ---------------------------------------------------------------------------------------------------

	private void portada(XWPFDocument doc, MpaBorradorDatos datos) {
		XWPFParagraph titulo = doc.createParagraph();
		titulo.setSpacingAfter(60);
		XWPFRun t = run(titulo, "MEMORANDO DE PLANIFICACIÓN DE AUDITORÍA", 20);
		t.setBold(true);
		t.setColor(AZUL);

		XWPFParagraph entidad = doc.createParagraph();
		entidad.setSpacingAfter(240);
		borde(entidad, false, AMARILLO, 24, 6);
		XWPFRun e = run(entidad, textoOVacio(datos.proyecto().getRazonSocial()), 13);
		e.setColor(GRIS_TEXTO);

		Map<String, String> ficha = new LinkedHashMap<>();
		ficha.put("Proyecto", datos.proyecto().getNombre());
		ficha.put("Entidad auditada", textoOVacio(datos.proyecto().getRazonSocial()));
		ficha.put("Período del encargo", fecha(datos.proyecto().getFechaInicio()) + " – " + fecha(datos.proyecto().getFechaFin()));
		ficha.put("Moneda", datos.proyecto().getMoneda() == Moneda.USD ? "Dólares estadounidenses (US$)" : "Bolivianos (Bs)");
		ficha.put("Borrador generado", LocalDate.now(ZONA).format(FECHA) + " por SAD-UCB");
		XWPFTable tabla = tabla(doc, new int[] {30, 70});
		boolean primera = true;
		for (Map.Entry<String, String> dato : ficha.entrySet()) {
			XWPFTableRow fila = primera ? tabla.getRow(0) : tabla.createRow();
			primera = false;
			XWPFTableCell etiqueta = fila.getCell(0);
			etiqueta.setColor(AZUL_CLARO);
			XWPFRun r = run(etiqueta.getParagraphs().get(0), dato.getKey(), TAMANO_TABLA);
			r.setBold(true);
			r.setColor(AZUL);
			run(fila.getCell(1).getParagraphs().get(0), dato.getValue(), TAMANO_TABLA);
		}

		XWPFParagraph aviso = doc.createParagraph();
		aviso.setSpacingBefore(200);
		sombreado(aviso, AMARILLO_CLARO);
		borde(aviso, "left", AMARILLO, 24, 6);
		XWPFRun a = run(aviso, "Borrador armado por el sistema con lo cargado en cada sub-fase. Los textos en gris y cursiva "
				+ "son marcadores por completar; revisar y editar en Word antes de la entrega. Lo marcado «IA» lo sugirió "
				+ "el asistente de inteligencia artificial y lo aceptó el equipo, con la justificación que se indica.", 9);
		a.setItalic(true);
		a.setColor(GRIS_TEXTO);
	}

	// --- Secciones -------------------------------------------------------------------------------------------------

	private void antecedentes(XWPFDocument doc, MpaBorradorDatos datos) {
		seccion(doc, "1. Antecedentes y conocimiento del negocio");
		EntornoExterno ee = datos.entornoExterno();
		campo(doc, "Sector económico", textoO(ee, EntornoExterno::getSectorEconomico));
		// El texto completo de los dos marcos va en el numeral 11, que es la sección que el MPA tiene
		// para eso. Acá solo la remisión: el .docx se edita a mano en Word antes de entregarse, y dos
		// copias del mismo párrafo divergen a la primera corrección.
		campo(doc, "Marco regulatorio y normativo", remisionMarcos(ee));
		campo(doc, "Factores económicos actuales", textoO(ee, EntornoExterno::getFactoresEconomicosActuales));
		campo(doc, "Objetivos, estrategias y riesgos del negocio", textoO(ee, EntornoExterno::getObjetivosEstrategias));
		if (datos.competidores().isEmpty()) {
			placeholder(doc, "Competidores: " + SIN_DATOS);
		} else {
			campo(doc, "Competidores", String.join(", ", datos.competidores()));
		}

		NaturalezaEntidad ne = datos.naturalezaEntidad();
		campo(doc, "Actividad principal", textoO(ne, NaturalezaEntidad::getActividadPrincipal));
		campo(doc, "Estructura de propiedad", textoO(ne, NaturalezaEntidad::getEstructuraPropiedad));
		campo(doc, "Principales clientes", textoO(ne, NaturalezaEntidad::getPrincipalesClientes));
		// V69: NIA 315 y 550.
		campo(doc, "Entorno de tecnología de la información", textoO(ne, NaturalezaEntidad::getEntornoTi));
		campo(doc, "Partes relacionadas", textoO(ne, NaturalezaEntidad::getPartesRelacionadas));
	}

	private void objetivosYAlcance(XWPFDocument doc, MpaBorradorDatos datos) {
		seccion(doc, "2. Objetivos y alcance de la auditoría");
		AlcanceObjetivo ao = datos.alcanceObjetivo();
		campo(doc, "Objetivo principal", textoO(ao, AlcanceObjetivo::getObjetivoPrincipal));
		objetivosEspecificos(doc, ObjetivosEspecificos.partir(textoO(ao, AlcanceObjetivo::getObjetivosEspecificos)));
		campo(doc, "Alcance del trabajo", textoO(ao, AlcanceObjetivo::getAlcanceTrabajo));
		campo(doc, "Enfoque de la auditoría", textoO(ao, AlcanceObjetivo::getEnfoqueAuditoria));
	}

	// Uno por renglón y numerados (2026-09-22): antes era un párrafo, y una lista escrita a mano salía pegada.
	private void objetivosEspecificos(XWPFDocument doc, List<String> objetivos) {
		if (objetivos.isEmpty()) {
			placeholder(doc, "Objetivos específicos: (pendiente)");
			return;
		}
		etiqueta(doc.createParagraph(), "Objetivos específicos:");
		for (int i = 0; i < objetivos.size(); i++) {
			XWPFParagraph p = doc.createParagraph();
			p.setIndentationLeft(360);
			p.setSpacingAfter(40);
			run(p, (i + 1) + ". " + objetivos.get(i), TAMANO);
		}
	}

	private void equipoDeTrabajo(XWPFDocument doc, MpaBorradorDatos datos) {
		seccion(doc, "3. Equipo de trabajo");
		List<EquipoEncargo> equipo = datos.equipo();
		if (equipo.isEmpty()) {
			placeholder(doc, SIN_DATOS);
		} else {
			XWPFTable tabla = tablaConEncabezado(doc, new int[] {32, 28, 40}, "Nombre", "Cargo", "Responsabilidad");
			for (EquipoEncargo m : equipo) {
				fila(tabla, m.getNombre(), textoOVacio(m.getCargo()), textoOVacio(m.getResponsabilidad()));
			}
		}
		placeholder(doc, "Verificar que el equipo listado siga vigente antes de enviar la versión final.");

		// V71 (NIA 220): lo que declaró cada miembro del proyecto en el sistema.
		if (!datos.independencia().isEmpty()) {
			subseccion(doc, "Independencia del equipo");
			XWPFTable tabla = tablaConEncabezado(doc, new int[] {32, 18, 50}, "Miembro", "Rol", "Declaración");
			for (MpaBorradorDatos.IndependenciaMiembro m : datos.independencia()) {
				String declaracion = !m.declarada()
						? "(pendiente)"
						: m.situacion() == null ? "Sin situaciones que afecten su independencia" : "Informó: " + m.situacion();
				fila(tabla, m.nombre(), rolEnPalabras(m.rol()), declaracion);
			}
		}
	}

	/** «SOCIO» → «Socio», como se lee en la pantalla. */
	private static String rolEnPalabras(String rol) {
		return rol.isEmpty() ? rol : rol.charAt(0) + rol.substring(1).toLowerCase(BOLIVIA);
	}

	private void presupuestoYRecursos(XWPFDocument doc, MpaBorradorDatos datos) {
		seccion(doc, "4. Presupuesto de tiempo y recursos");
		TiempoRecurso tr = datos.tiempoRecurso();
		if (tr == null) {
			placeholder(doc, SIN_DATOS);
		} else {
			campo(doc, "Presupuesto", tr.getPresupuesto() == null ? "" : monto(tr.getPresupuesto(), tr.getMoneda()));
			campo(doc, "Fecha de inicio", fecha(tr.getFechaInicio()));
			campo(doc, "Fecha de fin", fecha(tr.getFechaFin()));
			campo(doc, "Trabajo de campo", fecha(tr.getFechaTrabajoCampoInicio()) + " – " + fecha(tr.getFechaTrabajoCampoFin()));
			campo(doc, "Reunión de cierre con gerencia", fecha(tr.getFechaReunionCierreGerencia()));
		}
		if (datos.sucursales().isEmpty()) {
			placeholder(doc, "Sucursales: " + SIN_DATOS);
		} else {
			campo(doc, "Sucursales", String.join(", ", datos.sucursales()));
		}

		subseccion(doc, "Informes a emitir");
		if (datos.entregables().isEmpty()) {
			placeholder(doc, SIN_DATOS);
		} else {
			for (TipoEntregable entregable : datos.entregables()) {
				vineta(doc, entregable.toString());
			}
		}
	}

	private void materialidad(XWPFDocument doc, MpaBorradorDatos datos) {
		seccion(doc, "5. Determinación de la importancia relativa");
		Materialidad m = datos.materialidad();
		if (m == null) {
			placeholder(doc, SIN_DATOS);
			return;
		}
		Moneda moneda = datos.proyecto().getMoneda();
		XWPFTable tabla = tablaConEncabezado(doc, new int[] {55, 45}, "Detalle", "Valor");
		fila(tabla, "Punto de referencia", textoOVacio(m.getPuntoReferencia()));
		fila(tabla, "Valor base", montoOPendiente(m.getValorBase(), moneda));
		fila(tabla, "Porcentaje seleccionado", porcentaje(m.getPorcentajeSeleccionado()));
		fila(tabla, "Materialidad (criterio mín.–máx.)",
				montoOPendiente(m.getMaterialidadCriterioMin(), moneda) + " – " + montoOPendiente(m.getMaterialidadCriterioMax(), moneda));
		fila(tabla, "Materialidad global", redondeadoOCalculado(m.getValorRedondeado(), m.getValorCalculado(), moneda));
		if (m.getResultadoNormalizado() != null) {
			fila(tabla, "Resultado normalizado (materialidad global)", montoOPendiente(m.getResultadoNormalizado(), moneda));
		}
		fila(tabla, "Porcentaje de desempeño", porcentaje(m.getPorcentajeDesempeno()));
		fila(tabla, "Materialidad de desempeño",
				redondeadoOCalculado(m.getValorDesempenoRedondeado(), m.getValorDesempenoCalculado(), moneda));
		// V68 (NIA 450): el umbral, solo si se definió; las materialidades anteriores no lo tienen.
		if (m.getPorcentajeInsignificante() != null) {
			fila(tabla, "Umbral de errores claramente insignificantes ("
					+ porcentaje(m.getPorcentajeInsignificante()) + " de la materialidad global)",
					montoOPendiente(m.getValorInsignificante(), moneda));
		}
		// V68 (NIA 320): la justificación del punto de referencia y del porcentaje.
		if (m.getJustificacion() != null && !m.getJustificacion().isBlank()) {
			subseccion(doc, "Justificación del punto de referencia y del porcentaje");
			parrafo(doc, m.getJustificacion().strip());
		}

		if (!datos.cuentasMateriales().isEmpty()) {
			subseccion(doc, "Materialidad específica por cuenta");
			XWPFTable cuentas = tablaConEncabezado(doc, new int[] {50, 25, 25}, "Cuenta", "Saldo", "Resultado normalizado");
			for (MaterialidadEspecifica c : datos.cuentasMateriales()) {
				fila(cuentas,
						textoOVacio(c.getCuenta()),
						montoOPendiente(c.getSaldo(), moneda),
						c.getResultadoNormalizado() == null ? "—" : montoOPendiente(c.getResultadoNormalizado(), moneda));
			}
		}
	}

	private void valoracionDeRiesgo(XWPFDocument doc, MpaBorradorDatos datos) {
		seccion(doc, "6. Valoración del riesgo");
		List<Riesgo> riesgos = datos.riesgos();
		if (riesgos.isEmpty()) {
			placeholder(doc, SIN_DATOS);
		} else {
			// El .docx se lee fuera del sistema, así que las siglas se explican antes de la tabla.
			parrafo(doc, "Modelo de riesgo de auditoría (NIA 200): RI = riesgo inherente, valorado por impacto y "
					+ "probabilidad; RC = riesgo de control; RIM = riesgo de incorrección material, combinación de "
					+ "ambos; RD = riesgo de detección aceptado. A mayor RIM, menor RD aceptable y mayor alcance de "
					+ "las pruebas sustantivas.");
			// Seis columnas y no ocho: con más, la descripción —lo único que alguien lee de corrido— queda en una
			// tira de palabras cortadas. Los anchos se fijan para que sea la columna más ancha.
			XWPFTable tabla = tablaConEncabezado(doc, new int[] {34, 13, 11, 12, 10, 20},
					"Descripción", "Ciclo", "Manejo", "Impacto x Probabilidad", "Puntuación", "RI / RC → RIM (RD)");
			for (Riesgo r : riesgos) {
				XWPFTableRow f = fila(tabla,
						"",
						textoOVacio(r.getCicloNombre()),
						r.getManejoRiesgo() == null ? "" : r.getManejoRiesgo().toString(),
						textoOVacio(r.getImpacto()) + " x " + textoOVacio(r.getProbabilidad()),
						textoOVacio(r.getPuntuacion()),
						modeloDeRiesgo(r));
				descripcionConMarca(f.getCell(0), textoOVacio(r.getDescripcion()), r.isSugeridoPorIa(), r.getReferenciaNia());
			}
			// Fuera de la tabla, como las sugerencias aceptadas: una columna más dejaría la descripción en tiras.
			justificados(doc, "Justificación de la valoración", "Por qué este nivel: ", riesgos.stream()
					.filter(r -> r.getJustificacionNivel() != null && !r.getJustificacionNivel().isBlank())
					.map(r -> new String[] {
						r.getDescripcion() + " (" + textoOVacio(r.getImpacto()) + " x " + textoOVacio(r.getProbabilidad()) + ")",
						r.getJustificacionNivel()
					})
					.toList());
			aceptadosDeIa(doc, "Riesgos sugeridos por la IA y aceptados por el equipo", riesgos.stream()
					.filter(Riesgo::isSugeridoPorIa)
					.map(r -> new String[] {conRespaldo(r.getDescripcion(), r.isSinRespaldoNormativo()), r.getJustificacionAceptacion()})
					.toList());
		}

		factoresDeFraude(doc, datos.fraude());

		mapasDeCalor(doc, riesgos);

		// Las imágenes que el equipo haya subido aparte siguen listadas, para adjuntarlas a mano. Sin ninguna, el
		// anexo no se imprime: los mapas de arriba ya salen del sistema.
		if (!datos.mapasCalorAnexo().isEmpty()) {
			subseccion(doc, "Anexo: Mapa de calor de riesgos");
			placeholder(doc, "Imágenes del mapa de calor subidas al sistema, para adjuntar:");
			for (String nombreArchivo : datos.mapasCalorAnexo()) {
				placeholder(doc, "☐ " + nombreArchivo);
			}
		}
	}

	/**
	 * Los factores de riesgo de fraude de la NIA 240 (V72): solo los marcados «Sí», agrupados como en la norma, con la
	 * observación del equipo, y la conclusión. Sin evaluación guardada, la sección no se imprime.
	 */
	private void factoresDeFraude(XWPFDocument doc, MpaBorradorDatos.Fraude fraude) {
		if (fraude == null) {
			return;
		}
		subseccion(doc, "Factores de riesgo de fraude (NIA 240)");
		if (fraude.presentes().isEmpty()) {
			parrafo(doc, "El equipo no identificó factores de riesgo de fraude presentes en la entidad.");
		} else {
			parrafo(doc, "Factores de riesgo de fraude que el equipo identificó como presentes en la entidad:");
			String grupoActual = null;
			for (MpaBorradorDatos.FactorPresente f : fraude.presentes()) {
				if (!f.grupo().equals(grupoActual)) {
					grupoActual = f.grupo();
					XWPFParagraph p = doc.createParagraph();
					etiqueta(p, grupoActual);
				}
				vineta(doc, f.observacion() == null ? f.texto() : f.texto() + " Observación: " + f.observacion());
			}
		}
		if (fraude.conclusion() != null) {
			campo(doc, "Conclusión sobre el riesgo de fraude", fraude.conclusion());
		}
	}

	/**
	 * Los mapas de calor de 4.3 dibujados en el documento (pedido de auditoría, 2026-09-30): uno con todos los
	 * riesgos y, si el proyecto clasifica sus riesgos por ciclo, uno por cada ciclo que tenga alguno valorado. Antes
	 * el borrador solo dejaba un hueco para pegar una imagen.
	 */
	private void mapasDeCalor(XWPFDocument doc, List<Riesgo> riesgos) {
		subseccion(doc, "Mapas de calor del riesgo inherente");
		List<Riesgo> valorados = riesgos.stream()
				.filter(r -> r.getImpacto() != null && r.getProbabilidad() != null)
				.toList();
		if (valorados.isEmpty()) {
			placeholder(doc, "Todavía no hay riesgos valorados: el mapa se dibuja cuando tengan impacto y probabilidad.");
			return;
		}
		// Con keepNext, para que la explicación no quede sola al pie de una página y los mapas en la siguiente.
		XWPFParagraph leyenda = doc.createParagraph();
		leyenda.setSpacingAfter(100);
		leyenda.setKeepNext(true);
		run(leyenda, "Filas: impacto; columnas: probabilidad. Cada celda muestra cuántos riesgos caen en ella, y su "
				+ "color es la banda del riesgo inherente que resulta de impacto × probabilidad: verde, bajo (hasta "
				+ LIMITE_BAJO + "); amarillo, moderado (hasta " + LIMITE_MODERADO + "); rojo, alto.", TAMANO)
				.setColor(GRIS_TEXTO);
		mapaDeCalor(doc, "Todos los riesgos", valorados);

		Map<String, List<Riesgo>> porCiclo = new java.util.TreeMap<>(String.CASE_INSENSITIVE_ORDER);
		valorados.stream()
				.filter(r -> r.getCicloNombre() != null)
				.forEach(r -> porCiclo.computeIfAbsent(r.getCicloNombre(), k -> new ArrayList<>()).add(r));
		porCiclo.forEach((ciclo, delCiclo) -> mapaDeCalor(doc, "Ciclo: " + ciclo, delCiclo));
		List<Riesgo> sinCiclo = valorados.stream().filter(r -> r.getCicloNombre() == null).toList();
		if (!porCiclo.isEmpty() && !sinCiclo.isEmpty()) {
			mapaDeCalor(doc, "Sin ciclo asignado", sinCiclo);
		}
	}

	/** Una grilla de 5 × 5, con el impacto 5 arriba como en la pantalla. */
	private void mapaDeCalor(XWPFDocument doc, String titulo, List<Riesgo> riesgos) {
		XWPFParagraph encabezado = doc.createParagraph();
		encabezado.setSpacingBefore(160);
		encabezado.setSpacingAfter(60);
		encabezado.setKeepNext(true);
		XWPFRun t = run(encabezado, titulo, TAMANO);
		t.setBold(true);
		t.setColor(GRIS_TEXTO);
		run(encabezado, "  (" + riesgos.size() + (riesgos.size() == 1 ? " riesgo)" : " riesgos)"), TAMANO_TABLA)
				.setColor(GRIS_SUAVE);

		long[][] conteo = new long[6][6];
		riesgos.forEach(r -> conteo[r.getImpacto()][r.getProbabilidad()]++);

		XWPFTable tabla = tabla(doc, new int[] {25, 15, 15, 15, 15, 15});
		XWPFTableRow cabecera = tabla.getRow(0);
		celdaDeMapa(cabecera.getCell(0), "Impacto \\ Probabilidad", AZUL, "FFFFFF", true);
		for (int probabilidad = 1; probabilidad <= 5; probabilidad++) {
			celdaDeMapa(cabecera.getCell(probabilidad), String.valueOf(probabilidad), AZUL, "FFFFFF", true);
		}
		for (int impacto = 5; impacto >= 1; impacto--) {
			XWPFTableRow fila = tabla.createRow();
			fila.setCantSplitRow(true);
			celdaDeMapa(fila.getCell(0), String.valueOf(impacto), CEBRA, AZUL, true);
			for (int probabilidad = 1; probabilidad <= 5; probabilidad++) {
				long cantidad = conteo[impacto][probabilidad];
				String color = switch (ModeloRiesgoAuditoria.inherenteDe((short) (impacto * probabilidad))) {
					case BAJO -> MAPA_BAJO;
					case MODERADO -> MAPA_MODERADO;
					case ALTO -> MAPA_ALTO;
				};
				celdaDeMapa(fila.getCell(probabilidad), cantidad == 0 ? "" : String.valueOf(cantidad), color, GRIS_TEXTO, true);
			}
		}
	}

	private void celdaDeMapa(XWPFTableCell celda, String texto, String fondo, String colorTexto, boolean negrita) {
		celda.setColor(fondo);
		XWPFParagraph p = celda.getParagraphs().get(0);
		p.setAlignment(ParagraphAlignment.CENTER);
		p.setKeepNext(true);
		XWPFRun r = run(p, texto, TAMANO_TABLA);
		r.setBold(negrita);
		r.setColor(colorTexto);
	}

	/**
	 * Los asuntos clave de la 5.1 (V53, B7), al final de la sección 6: salen de la valoración del riesgo, y así no se
	 * corre la numeración de las secciones del formato. Cada uno con sus tres campos; el que falta, «(pendiente)».
	 */
	private void asuntosClave(XWPFDocument doc, MpaBorradorDatos datos) {
		subseccion(doc, "Asuntos clave de auditoría");
		if (datos.asuntosClave().isEmpty()) {
			placeholder(doc, SIN_DATOS);
			return;
		}
		int n = 1;
		for (AsuntoClaveResponse a : datos.asuntosClave()) {
			XWPFParagraph p = doc.createParagraph();
			p.setSpacingBefore(120);
			p.setSpacingAfter(60);
			p.setKeepNext(true);
			etiqueta(p, n++ + ". " + a.titulo());
			campo(doc, "Lo que hace la empresa", a.practicaEmpresa());
			campo(doc, "Lo que dice la norma", a.criterioNormativo());
			campo(doc, "Lo que hace el auditor", a.respuestaAuditor());
			if (a.fuente() != null && !a.fuente().isBlank()) {
				campo(doc, "Fuente", a.fuente());
			}
		}
		aceptadosDeIa(doc, "Asuntos clave sugeridos por la IA y aceptados por el equipo", datos.asuntosClave().stream()
				.filter(AsuntoClaveResponse::sugeridoPorIa)
				.map(a -> new String[] {conRespaldo(a.titulo(), a.sinRespaldoNormativo()), a.justificacionAceptacion()})
				.toList());
	}

	/**
	 * El programa de auditoría de 5.3 (2026-09-29): la respuesta del auditor a los riesgos valorados (NIA 330),
	 * agrupado como en la pantalla: primero los ciclos, después las cuentas (V52) y al final los que no tienen ninguno.
	 */
	private void programaDeAuditoria(XWPFDocument doc, MpaBorradorDatos datos) {
		seccion(doc, "7. Planificación detallada: programa de auditoría");
		List<ProcedimientoResponse> procedimientos = datos.procedimientos();
		if (procedimientos.isEmpty()) {
			placeholder(doc, SIN_DATOS);
			return;
		}
		parrafo(doc, "Cada procedimiento responde a un riesgo evaluado en la sección 6: el programa es la respuesta "
				+ "del auditor a esos riesgos (NIA 330).");
		// Una cuenta escrita de dos formas («Clientes» y «clientes») es un solo grupo, con el título de la primera.
		Map<String, String> tituloPorClave = new LinkedHashMap<>();
		Map<String, List<ProcedimientoResponse>> porGrupo = new LinkedHashMap<>();
		procedimientos.stream()
				.sorted(Comparator.comparingInt(MpaBorradorGenerator::ordenDeGrupo)
						.thenComparing(p -> NombreComparable.de(p.cicloNombre() != null ? p.cicloNombre() : p.cuenta())))
				.forEach(p -> {
					String clave = ordenDeGrupo(p) + ":" + NombreComparable.de(p.cicloNombre() != null ? p.cicloNombre() : p.cuenta());
					tituloPorClave.putIfAbsent(clave, p.cicloNombre() != null
							? "Ciclo: " + p.cicloNombre()
							: p.cuenta() != null ? "Cuenta: " + p.cuenta() : "Sin ciclo ni cuenta");
					porGrupo.computeIfAbsent(clave, k -> new ArrayList<>()).add(p);
				});
		for (Map.Entry<String, List<ProcedimientoResponse>> grupo : porGrupo.entrySet()) {
			subseccion(doc, tituloPorClave.get(grupo.getKey()));
			XWPFTable tabla = tablaConEncabezado(doc, new int[] {24, 38, 13, 15, 10},
					"Riesgo", "Procedimiento", "Aserciones", "Responsable", "Ref. P/T");
			for (ProcedimientoResponse p : grupo.getValue()) {
				XWPFTableRow f = fila(tabla,
						p.riesgoDescripcion() == null ? "General" : p.riesgoDescripcion(),
						"",
						p.aserciones().isEmpty()
								? "—"
								: p.aserciones().stream().map(this::asercion).collect(Collectors.joining(", ")),
						p.responsable() == null ? "Sin asignar" : p.responsable(),
						p.referenciaPapelTrabajo() == null ? "—" : p.referenciaPapelTrabajo());
				descripcionConMarca(f.getCell(1), p.procedimiento(), p.sugeridoPorIa(), p.referenciaNia());
			}
		}
		aceptadosDeIa(doc, "Procedimientos sugeridos por la IA y aceptados por el equipo", procedimientos.stream()
				.filter(ProcedimientoResponse::sugeridoPorIa)
				.map(p -> new String[] {conRespaldo(p.procedimiento(), p.sinRespaldoNormativo()), p.justificacionAceptacion()})
				.toList());
	}

	/** Ciclos primero, después cuentas, y al final los que no tienen ninguno (V52). */
	private static int ordenDeGrupo(ProcedimientoResponse p) {
		return p.cicloNombre() != null ? 0 : p.cuenta() != null ? 1 : 2;
	}

	/** "Alto / Moderado → Alto (RD Bajo)", o "(pendiente)" mientras el riesgo no esté valorado del todo. */
	private String modeloDeRiesgo(Riesgo r) {
		NivelRiesgo inherente = ModeloRiesgoAuditoria.inherenteDe(r.getPuntuacion());
		NivelRiesgo incorreccion = ModeloRiesgoAuditoria.incorreccionMaterial(inherente, r.getRiesgoControl());
		if (incorreccion == null) {
			return "(pendiente)";
		}
		String deteccion = r.getRiesgoDeteccion() == null ? "sin definir" : etiqueta(r.getRiesgoDeteccion());
		return etiqueta(inherente) + " / " + etiqueta(r.getRiesgoControl()) + " → " + etiqueta(incorreccion)
				+ " (RD " + deteccion + ")";
	}

	private String etiqueta(NivelRiesgo nivel) {
		return switch (nivel) {
			case ALTO -> "Alto";
			case MODERADO -> "Moderado";
			case BAJO -> "Bajo";
		};
	}

	private String asercion(Asercion a) {
		return switch (a) {
			case EXISTENCIA -> "Existencia";
			case OCURRENCIA -> "Ocurrencia";
			case INTEGRIDAD -> "Integridad";
			case EXACTITUD -> "Exactitud";
			case VALORACION -> "Valoración";
			case CORTE -> "Corte";
			case CLASIFICACION -> "Clasificación";
			case DERECHOS_OBLIGACIONES -> "Derechos y obligaciones";
			case PRESENTACION -> "Presentación";
		};
	}

	private void controlInterno(XWPFDocument doc, MpaBorradorDatos datos) {
		seccion(doc, "8. Análisis de control interno");
		parrafo(doc, "Se subieron " + datos.cantidadCuestionarios() + " cuestionario(s) de control interno — ver anexos en el sistema.");

		// V70 (NIA 315): solo los ciclos que lo tienen escrito; sin ninguno, la sección no aparece.
		if (!datos.entendimientos().isEmpty()) {
			subseccion(doc, "Entendimiento de los ciclos de negocio");
			for (MpaBorradorDatos.EntendimientoCiclo e : datos.entendimientos()) {
				campo(doc, "Ciclo", e.cicloNombre());
				campo(doc, "Narrativa del proceso", e.narrativaProceso() == null ? "" : e.narrativaProceso());
				campo(doc, "Prueba de recorrido", e.pruebaRecorrido() == null ? "" : e.pruebaRecorrido());
			}
		}

		subseccion(doc, "Anexo: Flujogramas de ciclos de negocio");
		if (datos.flujogramas().isEmpty()) {
			placeholder(doc, "No se subieron flujogramas todavía. " + SIN_DATOS);
		} else {
			placeholder(doc,
					"Pegar aquí la imagen de cada flujograma subido en formato PNG/JPEG. Los subidos en PDF o Word no se "
							+ "pueden pegar como imagen — adjuntarlos aparte al enviar la versión final.");
			for (MpaBorradorDatos.FlujogramaAnexo f : datos.flujogramas()) {
				placeholder(doc, "☐ " + f.nombreArchivo() + "  (ciclo: " + f.cicloNombre() + ")");
			}
		}
	}

	private void origenYMetodologia(XWPFDocument doc) {
		seccion(doc, "9. Origen de la auditoría");
		placeholder(doc, "[Completar]");
		seccion(doc, "10. Metodología y técnicas de auditoría");
		placeholder(doc, "[Completar]");
	}

	private void normasAplicables(XWPFDocument doc, MpaBorradorDatos datos) {
		seccion(doc, "11. Normas y disposiciones legales aplicables");
		EntornoExterno ee = datos.entornoExterno();
		// Las etiquetas explican la diferencia entre los dos marcos dentro del propio documento: el
		// .docx lo lee un docente fuera del sistema, sin los textos de ayuda del formulario a mano.
		// Mismo criterio que la leyenda de siglas de la sección 6.
		campo(doc, "Marco regulatorio — leyes, entes reguladores y obligaciones sectoriales que rigen a la entidad",
				textoO(ee, EntornoExterno::getMarcoRegulatorio));
		campo(doc, "Marco normativo — normas con las que se preparan los estados financieros y normas de auditoría "
				+ "aplicables", textoO(ee, EntornoExterno::getMarcoNormativo));
		// V69 (NIA 250): junto a los marcos, que es donde el MPA trata las leyes.
		campo(doc, "Cumplimiento de leyes y regulaciones — cómo las cumple la entidad y riesgo de incumplimiento (NIA 250)",
				textoO(ee, EntornoExterno::getCumplimientoLeyes));
		placeholder(doc, "[Completar] con las demás disposiciones que apliquen al encargo.");
	}

	private void honorariosYFacturacion(XWPFDocument doc) {
		seccion(doc, "12. Honorarios y facturación");
		placeholder(doc, "[Completar]");
	}

	/**
	 * Remisión al numeral 11 cuando hay al menos un marco cargado. Con los dos vacíos devuelve "" para
	 * que la sección 1 marque el hueco como siempre, en vez de mandar al lector a una sección vacía.
	 */
	private String remisionMarcos(EntornoExterno ee) {
		boolean hayAlguno = !textoO(ee, EntornoExterno::getMarcoRegulatorio).isBlank()
				|| !textoO(ee, EntornoExterno::getMarcoNormativo).isBlank();
		return hayAlguno ? "ver el numeral 11." : "";
	}

	/** Tres firmas en una tabla sin bordes, con la línea donde se firma. */
	private void aprobacion(XWPFDocument doc) {
		seccion(doc, "Aprobación");
		XWPFTable tabla = tabla(doc, new int[] {34, 33, 33});
		tabla.removeBorders();
		String[] roles = {"Elaborado por", "Revisado por", "Aprobado por"};
		XWPFTableRow fila = tabla.getRow(0);
		for (int i = 0; i < roles.length; i++) {
			XWPFTableCell celda = fila.getCell(i);
			XWPFParagraph linea = celda.getParagraphs().get(0);
			linea.setSpacingBefore(900);
			linea.setAlignment(ParagraphAlignment.CENTER);
			linea.setIndentationLeft(240);
			linea.setIndentationRight(240);
			borde(linea, "bottom", GRIS_SUAVE, 6, 1);
			run(linea, " ", TAMANO_TABLA);
			XWPFParagraph rol = celda.addParagraph();
			rol.setAlignment(ParagraphAlignment.CENTER);
			rol.setSpacingBefore(40);
			XWPFRun r = run(rol, roles[i], TAMANO_TABLA);
			r.setBold(true);
			r.setColor(AZUL);
			XWPFParagraph nombre = celda.addParagraph();
			nombre.setAlignment(ParagraphAlignment.CENTER);
			run(nombre, "Nombre y cargo", 8.5).setColor(GRIS_SUAVE);
			XWPFParagraph fecha = celda.addParagraph();
			fecha.setAlignment(ParagraphAlignment.CENTER);
			fecha.setSpacingBefore(120);
			run(fecha, "Fecha: ____ / ____ / ________", 8.5).setColor(GRIS_SUAVE);
		}
	}

	// --- IA ----------------------------------------------------------------------------------------------------------

	/**
	 * La descripción (de un riesgo o un procedimiento) con la marca «IA» si vino de la IA, y la referencia normativa
	 * debajo en gris. La marca es un rótulo sombreado de azul claro, no un color de texto: se lee igual impreso en
	 * blanco y negro.
	 */
	private void descripcionConMarca(XWPFTableCell celda, String texto, boolean ia, String referencia) {
		XWPFParagraph p = celda.getParagraphs().get(0);
		if (ia) {
			XWPFRun marca = run(p, " IA ", 7.5);
			marca.setBold(true);
			marca.setColor(AZUL);
			sombreado(marca, AZUL_CLARO);
			run(p, " ", TAMANO_TABLA);
		}
		run(p, texto, TAMANO_TABLA);
		if (referencia != null && !referencia.isBlank()) {
			XWPFParagraph ref = celda.addParagraph();
			run(ref, referencia, 8).setColor(GRIS_SUAVE);
		}
	}

	/** Debajo de la tabla, por qué el equipo aceptó cada sugerencia de la IA. Nada si no hubo ninguna. */
	/** Lo aceptado de una sugerencia sin respaldo normativo (V54) lo dice, para que el docente lo distinga. */
	private static String conRespaldo(String texto, boolean sinRespaldo) {
		return sinRespaldo ? recortar(texto, 130) + " (sin respaldo normativo)" : texto;
	}

	private void aceptadosDeIa(XWPFDocument doc, String titulo, List<String[]> aceptados) {
		justificados(doc, titulo, "Aceptado porque: ", aceptados);
	}

	/** Una lista de {qué, por qué}, cada uno en un recuadro con borde azul. Sin elementos, no se imprime nada. */
	private void justificados(XWPFDocument doc, String titulo, String etiqueta, List<String[]> aceptados) {
		if (aceptados.isEmpty()) {
			return;
		}
		XWPFParagraph encabezado = doc.createParagraph();
		encabezado.setSpacingBefore(160);
		encabezado.setSpacingAfter(60);
		XWPFRun t = run(encabezado, titulo, 9.5);
		t.setBold(true);
		t.setColor(AZUL);
		for (String[] a : aceptados) {
			XWPFParagraph p = doc.createParagraph();
			p.setIndentationLeft(284);
			p.setSpacingAfter(60);
			sombreado(p, AZUL_CLARO);
			borde(p, "left", AZUL, 12, 4);
			XWPFRun que = run(p, recortar(a[0], 160), 9);
			que.setBold(true);
			que.setColor(GRIS_TEXTO);
			p.createRun().addBreak();
			XWPFRun porque = run(p, etiqueta, 9);
			porque.setItalic(true);
			porque.setColor(GRIS_SUAVE);
			run(p, a[1] == null || a[1].isBlank() ? "(sin justificación registrada)" : a[1], 9).setColor(GRIS_TEXTO);
		}
	}

	// --- Helpers de formato -------------------------------------------------------------------------------------------

	private XWPFRun run(XWPFParagraph p, String texto, double tamano) {
		XWPFRun r = p.createRun();
		r.setFontFamily(FUENTE);
		r.setFontSize(tamano);
		r.setText(texto);
		return r;
	}

	private void seccion(XWPFDocument doc, String texto) {
		XWPFParagraph p = doc.createParagraph();
		p.setSpacingBefore(360);
		p.setSpacingAfter(120);
		p.setKeepNext(true);
		borde(p, false, GRIS_BORDE, 6, 2);
		XWPFRun r = run(p, texto, 13);
		r.setBold(true);
		r.setColor(AZUL);
	}

	private void subseccion(XWPFDocument doc, String texto) {
		XWPFParagraph p = doc.createParagraph();
		p.setSpacingBefore(200);
		p.setSpacingAfter(80);
		p.setKeepNext(true);
		XWPFRun r = run(p, texto, 11);
		r.setBold(true);
		r.setColor(AZUL);
	}

	private void parrafo(XWPFDocument doc, String texto) {
		XWPFParagraph p = doc.createParagraph();
		p.setSpacingAfter(100);
		run(p, texto, TAMANO).setColor(GRIS_TEXTO);
	}

	private void vineta(XWPFDocument doc, String texto) {
		XWPFParagraph p = doc.createParagraph();
		p.setIndentationLeft(284);
		p.setSpacingAfter(40);
		run(p, "• " + texto, TAMANO);
	}

	/** "Etiqueta: valor", con la etiqueta en azul; con el valor vacío, el marcador de pendiente. */
	private void campo(XWPFDocument doc, String etiqueta, String valor) {
		if (valor == null || valor.isBlank()) {
			placeholder(doc, etiqueta + ": (pendiente)");
			return;
		}
		XWPFParagraph p = doc.createParagraph();
		p.setSpacingAfter(100);
		etiqueta(p, etiqueta + ": ");
		run(p, valor, TAMANO).setColor(GRIS_TEXTO);
	}

	private void etiqueta(XWPFParagraph p, String texto) {
		XWPFRun r = run(p, texto, TAMANO);
		r.setBold(true);
		r.setColor(AZUL);
	}

	private void placeholder(XWPFDocument doc, String texto) {
		XWPFParagraph p = doc.createParagraph();
		p.setSpacingAfter(100);
		XWPFRun r = run(p, texto, TAMANO);
		r.setItalic(true);
		r.setColor(GRIS_SUAVE);
	}

	/** Una tabla del ancho del texto, con los anchos de columna en porcentaje y bordes grises finos. */
	private XWPFTable tabla(XWPFDocument doc, int[] anchos) {
		XWPFTable tabla = doc.createTable(1, anchos.length);
		tabla.setWidth("100%");
		tabla.setCellMargins(60, 100, 60, 100);
		XWPFTable.XWPFBorderType linea = XWPFTable.XWPFBorderType.SINGLE;
		tabla.setTopBorder(linea, 4, 0, GRIS_BORDE);
		tabla.setBottomBorder(linea, 4, 0, GRIS_BORDE);
		tabla.setLeftBorder(linea, 4, 0, GRIS_BORDE);
		tabla.setRightBorder(linea, 4, 0, GRIS_BORDE);
		tabla.setInsideHBorder(linea, 4, 0, GRIS_BORDE);
		tabla.setInsideVBorder(linea, 4, 0, GRIS_BORDE);
		for (int i = 0; i < anchos.length; i++) {
			tabla.getRow(0).getCell(i).setWidth(anchos[i] + "%");
		}
		return tabla;
	}

	/** La fila de encabezado en azul 541 con texto blanco, repetida en cada página si la tabla se parte. */
	private XWPFTable tablaConEncabezado(XWPFDocument doc, int[] anchos, String... encabezados) {
		XWPFTable tabla = tabla(doc, anchos);
		XWPFTableRow cabecera = tabla.getRow(0);
		cabecera.setRepeatHeader(true);
		for (int i = 0; i < encabezados.length; i++) {
			XWPFTableCell celda = cabecera.getCell(i);
			celda.setColor(AZUL);
			XWPFRun r = run(celda.getParagraphs().get(0), encabezados[i], TAMANO_TABLA);
			r.setBold(true);
			r.setColor("FFFFFF");
		}
		return tabla;
	}

	/** Una fila nueva, con sombreado alterno para que una tabla larga se siga con la vista. */
	private XWPFTableRow fila(XWPFTable tabla, String... valores) {
		XWPFTableRow fila = tabla.createRow();
		boolean par = tabla.getRows().size() % 2 == 1;
		for (int i = 0; i < valores.length; i++) {
			XWPFTableCell celda = fila.getCell(i);
			if (par) {
				celda.setColor(CEBRA);
			}
			if (!valores[i].isEmpty()) {
				run(celda.getParagraphs().get(0), valores[i], TAMANO_TABLA).setColor(GRIS_TEXTO);
			}
		}
		return fila;
	}

	private void tabulacionDerecha(XWPFParagraph p, int posicion) {
		CTPPr ppr = ppr(p);
		CTTabStop tab = (ppr.isSetTabs() ? ppr.getTabs() : ppr.addNewTabs()).addNewTab();
		tab.setVal(STTabJc.RIGHT);
		tab.setPos(BigInteger.valueOf(posicion));
	}

	/** Borde de párrafo arriba ({@code arriba = true}) o abajo. {@code grosor} en octavos de punto. */
	private void borde(XWPFParagraph p, boolean arriba, String color, int grosor, int espacio) {
		borde(p, arriba ? "top" : "bottom", color, grosor, espacio);
	}

	private void borde(XWPFParagraph p, String lado, String color, int grosor, int espacio) {
		CTPPr ppr = ppr(p);
		CTPBdr bordes = ppr.isSetPBdr() ? ppr.getPBdr() : ppr.addNewPBdr();
		CTBorder b = switch (lado) {
			case "top" -> bordes.addNewTop();
			case "left" -> bordes.addNewLeft();
			default -> bordes.addNewBottom();
		};
		b.setVal(STBorder.SINGLE);
		b.setSz(BigInteger.valueOf(grosor));
		b.setSpace(BigInteger.valueOf(espacio));
		b.setColor(color);
	}

	private void sombreado(XWPFParagraph p, String color) {
		CTShd shd = ppr(p).addNewShd();
		shd.setVal(STShd.CLEAR);
		shd.setColor("auto");
		shd.setFill(color);
	}

	private void sombreado(XWPFRun r, String color) {
		CTR ctr = r.getCTR();
		CTRPr rpr = ctr.isSetRPr() ? ctr.getRPr() : ctr.addNewRPr();
		CTShd shd = rpr.addNewShd();
		shd.setVal(STShd.CLEAR);
		shd.setColor("auto");
		shd.setFill(color);
	}

	private CTPPr ppr(XWPFParagraph p) {
		return p.getCTP().isSetPPr() ? p.getCTP().getPPr() : p.getCTP().addNewPPr();
	}

	/** Un campo de Word (PAGE, NUMPAGES) que Word recalcula al abrir; el valor es solo el que se ve antes de eso. */
	private void campo(XWPFParagraph p, String instruccion, String valorInicial) {
		CTSimpleField campo = p.getCTP().addNewFldSimple();
		// MERGEFORMAT: al recalcular el campo, Word conserva el formato del resultado (8 pt, gris). Sin él lo
		// reemplaza por el formato por defecto, y los números salían más grandes y oscuros que "Página … de …".
		campo.setInstr(instruccion + " \\* MERGEFORMAT");
		CTR r = campo.addNewR();
		CTRPr rpr = r.addNewRPr();
		CTFonts f = rpr.addNewRFonts();
		f.setAscii(FUENTE);
		f.setHAnsi(FUENTE);
		rpr.addNewSz().setVal(BigInteger.valueOf(16));
		rpr.addNewColor().setVal(GRIS_SUAVE);
		r.addNewT().setStringValue(valorInicial);
	}

	// --- Formato de datos ---------------------------------------------------------------------------------------------

	/** "Bs 1.965.925,82" / "US$ 15.000,00": formato boliviano, con el símbolo de la moneda del proyecto. */
	private String monto(BigDecimal valor, Moneda moneda) {
		NumberFormat formato = NumberFormat.getNumberInstance(BOLIVIA);
		formato.setMinimumFractionDigits(2);
		formato.setMaximumFractionDigits(2);
		return (moneda == Moneda.USD ? "US$ " : "Bs ") + formato.format(valor);
	}

	/**
	 * El valor redondeado, que es el que usa el auditor; si todavía no se redondeó, el calculado con la aclaración.
	 * Antes decía "(pendiente)" aunque la materialidad estuviera calculada, y parecía que faltaba toda la sección.
	 */
	private String redondeadoOCalculado(BigDecimal redondeado, BigDecimal calculado, Moneda moneda) {
		if (redondeado != null) {
			return monto(redondeado, moneda) + " (redondeada)";
		}
		return calculado == null ? "(pendiente)" : monto(calculado, moneda) + " (calculada, sin redondear)";
	}

	private String montoOPendiente(BigDecimal valor, Moneda moneda) {
		return valor == null ? "(pendiente)" : monto(valor, moneda);
	}

	/** Las fracciones de la base (0,015) como porcentaje (1,5 %). */
	private String porcentaje(BigDecimal fraccion) {
		if (fraccion == null) {
			return "(pendiente)";
		}
		NumberFormat formato = NumberFormat.getNumberInstance(BOLIVIA);
		formato.setMaximumFractionDigits(2);
		return formato.format(fraccion.movePointRight(2)) + " %";
	}

	private String fecha(LocalDate fecha) {
		return fecha == null ? "(pendiente)" : fecha.format(FECHA);
	}

	private static String recortar(String texto, int largo) {
		if (texto == null) {
			return "";
		}
		return texto.length() <= largo ? texto : texto.substring(0, largo - 1).stripTrailing() + "…";
	}

	private <T> String textoO(T entidad, java.util.function.Function<T, String> extractor) {
		if (entidad == null) {
			return "";
		}
		String valor = extractor.apply(entidad);
		return valor == null ? "" : valor;
	}

	private String textoOVacio(Object valor) {
		return valor == null ? "(pendiente)" : valor.toString();
	}
}
