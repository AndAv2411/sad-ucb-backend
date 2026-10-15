package bo.edu.ucb.saducb.modules.cuestionario.service;

import bo.edu.ucb.saducb.modules.cuestionario.entity.CuestionarioRespuesta;
import bo.edu.ucb.saducb.modules.cuestionario.entity.RespuestaCuestionario;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigInteger;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.apache.poi.wp.usermodel.HeaderFooterType;
import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFFooter;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTFonts;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageMar;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageSz;
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTSectPr;
import org.springframework.stereotype.Component;

/**
 * El cuestionario de control interno llenado, en Word (V62, P7): para tenerlo fuera del sistema o adjuntarlo. Misma
 * identidad visual que el borrador del MPA (azul 541, Calibri, A4), pero más simple: un título con la entidad, y por cada
 * ciclo sus grupos con una tabla «N° · Pregunta · Sí · No · N/A» (una «X» en la respuesta; en blanco si falta) y las
 * observaciones del grupo debajo. La numeración es la de la pantalla ({@link OrdenCuestionario}): solo las aprobadas.
 */
@Component
public class CuestionarioLlenadoDocx {

	private static final String AZUL = "005289";
	private static final String GRIS_TEXTO = "374656";
	private static final String GRIS_SUAVE = "657789";
	private static final String GRIS_BORDE = "D3DCE5";
	private static final String CEBRA = "F4F7FA";
	private static final String FUENTE = "Calibri";
	private static final double TAMANO = 10.5;
	private static final double TAMANO_TABLA = 9.5;
	private static final int ANCHO_PAGINA = 11906;
	private static final int MARGEN_LATERAL = 1418;
	private static final ZoneId ZONA = ZoneId.of("America/La_Paz");
	private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
	private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

	/** Un ciclo (o las preguntas sin ciclo, con {@code ciclo} null) y la observación de cada grupo. */
	public record Bloque(String ciclo, List<OrdenCuestionario.Grupo> grupos,
			Function<OrdenCuestionario.Grupo, String> observacion) {
	}

	public record Datos(String proyecto, String razonSocial, String soloCiclo, List<Bloque> bloques,
			Map<Long, CuestionarioRespuesta> respuestas, String ultimaRespuestaPor, OffsetDateTime ultimaRespuestaEn) {
	}

	public record Archivo(String nombre, byte[] contenido) {
	}

	public Archivo generar(Datos datos) {
		try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
			pagina(doc);
			pie(doc);
			portada(doc, datos);
			if (datos.bloques().isEmpty()) {
				gris(doc, "Todavía no hay preguntas aprobadas en el cuestionario.");
			}
			for (Bloque b : datos.bloques()) {
				bloque(doc, b, datos.respuestas());
			}
			doc.write(salida);
			String nombre = "Cuestionario de control interno"
					+ (datos.soloCiclo() == null ? "" : " - " + datos.soloCiclo())
					+ " - " + datos.proyecto() + ".docx";
			return new Archivo(nombre.replaceAll("[\\\\/:*?\"<>|]", "-"), salida.toByteArray());
		} catch (IOException ex) {
			throw new UncheckedIOException("No se pudo generar el cuestionario llenado", ex);
		}
	}

	private void portada(XWPFDocument doc, Datos datos) {
		XWPFParagraph titulo = doc.createParagraph();
		titulo.setSpacingAfter(60);
		XWPFRun t = run(titulo, "CUESTIONARIO DE CONTROL INTERNO", 18);
		t.setBold(true);
		t.setColor(AZUL);

		XWPFParagraph entidad = doc.createParagraph();
		entidad.setSpacingAfter(40);
		XWPFRun e = run(entidad, datos.razonSocial() == null ? datos.proyecto() : datos.razonSocial(), 13);
		e.setColor(GRIS_TEXTO);

		long total = datos.bloques().stream().flatMap(b -> b.grupos().stream()).mapToLong(g -> g.preguntas().size()).sum();
		long respondidas = datos.bloques().stream().flatMap(b -> b.grupos().stream())
				.flatMap(g -> g.preguntas().stream())
				.filter(i -> datos.respuestas().containsKey(i.pregunta().getId()))
				.count();
		StringBuilder resumen = new StringBuilder(datos.proyecto())
				.append(" · ").append(respondidas).append(" de ").append(total)
				.append(total == 1 ? " pregunta respondida" : " preguntas respondidas");
		if (datos.ultimaRespuestaEn() != null) {
			resumen.append(" · última respuesta de ").append(datos.ultimaRespuestaPor()).append(" el ")
					.append(datos.ultimaRespuestaEn().atZoneSameInstant(ZONA).format(FECHA_HORA));
		}
		XWPFParagraph p = doc.createParagraph();
		p.setSpacingAfter(240);
		run(p, resumen.toString(), 9).setColor(GRIS_SUAVE);
	}

	private void bloque(XWPFDocument doc, Bloque b, Map<Long, CuestionarioRespuesta> respuestas) {
		XWPFParagraph titulo = doc.createParagraph();
		titulo.setSpacingBefore(240);
		titulo.setSpacingAfter(80);
		titulo.setKeepNext(true);
		XWPFRun t = run(titulo, b.ciclo() == null ? "Preguntas sin ciclo" : "Ciclo: " + b.ciclo(), 13);
		t.setBold(true);
		t.setColor(AZUL);

		boolean conSecciones = b.grupos().stream().anyMatch(g -> g.seccion() != null);
		for (OrdenCuestionario.Grupo g : b.grupos()) {
			if (conSecciones) {
				XWPFParagraph s = doc.createParagraph();
				s.setSpacingBefore(160);
				s.setSpacingAfter(60);
				s.setKeepNext(true);
				XWPFRun r = run(s, g.seccion() == null ? "Sin sección" : g.seccion().getNombre(), 11);
				r.setBold(true);
				r.setColor(GRIS_TEXTO);
			}
			tabla(doc, g, respuestas);
			String observacion = b.observacion().apply(g);
			XWPFParagraph o = doc.createParagraph();
			o.setSpacingBefore(80);
			o.setSpacingAfter(120);
			XWPFRun etiqueta = run(o, "Observaciones: ", TAMANO);
			etiqueta.setBold(true);
			etiqueta.setColor(AZUL);
			if (observacion == null || observacion.isBlank()) {
				XWPFRun r = run(o, "sin observaciones.", TAMANO);
				r.setItalic(true);
				r.setColor(GRIS_SUAVE);
			} else {
				run(o, observacion, TAMANO).setColor(GRIS_TEXTO);
			}
		}
	}

	private void tabla(XWPFDocument doc, OrdenCuestionario.Grupo g, Map<Long, CuestionarioRespuesta> respuestas) {
		int[] anchos = {8, 62, 10, 10, 10};
		String[] encabezados = {"N°", "Pregunta", "Sí", "No", "N/A"};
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
		XWPFTableRow cabecera = tabla.getRow(0);
		cabecera.setRepeatHeader(true);
		for (int i = 0; i < anchos.length; i++) {
			XWPFTableCell celda = cabecera.getCell(i);
			celda.setWidth(anchos[i] + "%");
			celda.setColor(AZUL);
			XWPFParagraph p = celda.getParagraphs().get(0);
			if (i != 1) {
				p.setAlignment(ParagraphAlignment.CENTER);
			}
			XWPFRun r = run(p, encabezados[i], TAMANO_TABLA);
			r.setBold(true);
			r.setColor("FFFFFF");
		}
		for (OrdenCuestionario.Item item : g.preguntas()) {
			XWPFTableRow fila = tabla.createRow();
			boolean cebra = tabla.getRows().size() % 2 == 1;
			CuestionarioRespuesta r = respuestas.get(item.pregunta().getId());
			RespuestaCuestionario valor = r == null ? null : r.getRespuesta();
			String[] celdas = {
				String.valueOf(item.numero()),
				item.pregunta().getTexto(),
				valor == RespuestaCuestionario.SI ? "X" : "",
				valor == RespuestaCuestionario.NO ? "X" : "",
				valor == RespuestaCuestionario.NO_APLICA ? "X" : "",
			};
			for (int i = 0; i < celdas.length; i++) {
				XWPFTableCell celda = fila.getCell(i);
				if (cebra) {
					celda.setColor(CEBRA);
				}
				XWPFParagraph p = celda.getParagraphs().get(0);
				if (i != 1) {
					p.setAlignment(ParagraphAlignment.CENTER);
				}
				if (!celdas[i].isEmpty()) {
					XWPFRun run = run(p, celdas[i], TAMANO_TABLA);
					run.setColor(GRIS_TEXTO);
					run.setBold(i >= 2);
				}
			}
		}
	}

	private void gris(XWPFDocument doc, String texto) {
		XWPFParagraph p = doc.createParagraph();
		XWPFRun r = run(p, texto, TAMANO);
		r.setItalic(true);
		r.setColor(GRIS_SUAVE);
	}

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
		margenes.setTop(BigInteger.valueOf(1418));
		margenes.setBottom(BigInteger.valueOf(1418));
		margenes.setLeft(BigInteger.valueOf(MARGEN_LATERAL));
		margenes.setRight(BigInteger.valueOf(MARGEN_LATERAL));
	}

	private void pie(XWPFDocument doc) {
		XWPFFooter pie = doc.createFooter(HeaderFooterType.DEFAULT);
		XWPFParagraph p = pie.createParagraph();
		p.setAlignment(ParagraphAlignment.CENTER);
		run(p, "SAD-UCB · Cuestionario de control interno · generado el " + LocalDate.now(ZONA).format(FECHA), 8)
				.setColor(GRIS_SUAVE);
	}

	private XWPFRun run(XWPFParagraph p, String texto, double tamano) {
		XWPFRun r = p.createRun();
		r.setFontFamily(FUENTE);
		r.setFontSize(tamano);
		r.setText(texto);
		return r;
	}
}
